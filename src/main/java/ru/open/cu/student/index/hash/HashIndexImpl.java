package ru.open.cu.student.index.hash;

import ru.open.cu.student.index.IndexType;
import ru.open.cu.student.index.TID;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Реализация хеш-индекса с поддержкой линейного хеширования.
 * <p>
 * Архитектура на диске (см. семинар 7):
 * - Page 0: MetaPage (параметры индекса)
 * - Page 1-16: Primary bucket pages (первичные страницы бакетов)
 * - Page 17+: Overflow pages (цепочки переполнения)
 * - Optional: Bitmap pages (для эффективного переиспользования overflow)
 * <p>
 * Линейное хеширование:
 * - При переполнении добавляем ровно один новый бакет
 * - Раскалываем один старый бакет (распределяем записи по битам хеша)
 * - Обновляем маски (lowmask, highmask)
 * <p>
 * Сложность:
 * - insert: O(1) в среднем (может O(log n) при split'е)
 * - search: O(1) в среднем
 */
public class HashIndexImpl implements HashIndex {
    private final String indexName;
    private final String columnName;

    /**
     * Максимальное количество записей на одной странице (эмуляция ограничения
     * по размеру страницы для in‑memory реализации).
     */
    private static final int MAX_RECORDS_PER_PAGE = 128;

    // ===== МЕТАДАННЫЕ ИНДЕКСА (кешируются в памяти) =====

    /**
     * Метастраница индекса.
     */
    private record MetaPage(
            int numBuckets,     // Текущее количество бакетов (всегда степень 2)
            int maxBucket,      // max_bucket для линейного хеширования
            int lowmask,        // Маска для "старых" корзин
            int highmask,       // Маска для расширенных корзин
            int splitPointer,   // Какой бакет раскалывать дальше (0 to maxBucket)
            long recordCount    // Количество записей в индексе
    ) {
    }

    private MetaPage metaPage;

    /**
     * Кеш всех страниц (первичных и overflow) по pageId.
     * В реальной дисковой реализации содержимое страниц будет храниться
     * на диске, а здесь мы моделируем их в памяти.
     */
    private final Map<Integer, BucketPage> bucketCache = new HashMap<>();

    /**
     * Счётчик для выдачи новых pageId под overflow‑страницы.
     * Считаем, что:
     *   pageId = bucketId + 1 для первичных страниц;
     *   0 — условная "метастраница".
     */
    private int nextPageId;

    /**
     * Конструктор хеш-индекса.
     * Инициализирует индекс с 16 первичными бакетами.
     */
    public HashIndexImpl(String indexName, String columnName) {
        this.indexName = indexName;
        this.columnName = columnName;

        this.metaPage = new MetaPage(
                16,     // numBuckets
                15,     // maxBucket
                0xF,    // lowmask = 0b1111 (4 бита)
                0xF,    // highmask
                0,      // splitPointer
                0L      // recordCount
        );

        // Инициализируем первичные страницы бакетов (bucketId [0..15] -> pageId [1..16])
        this.nextPageId = 1 + this.metaPage.numBuckets;
        for (int bucket = 0; bucket < metaPage.numBuckets; bucket++) {
            int pageId = primaryPageId(bucket);
            bucketCache.put(pageId, new BucketPage(pageId));
        }
    }

    @Override
    public void insert(Comparable<?> key, TID tid) {
        if (key == null || tid == null) {
            throw new IllegalArgumentException("key and tid must be non-null");
        }

        // 1. Вычислить hash(key)
        int hash = hashFunction(key);
        // 2. Определить бакет по маскам
        int bucket = computeBucket(hash);

        // 3. Вставка в цепочку страниц выбранного бакета.
        boolean overflowHappened = insertIntoBucket(bucket, new BucketRecord(key, hash, tid), true);

        // 4. Обновить счётчики
        metaPage = new MetaPage(
                metaPage.numBuckets,
                metaPage.maxBucket,
                metaPage.lowmask,
                metaPage.highmask,
                metaPage.splitPointer,
                metaPage.recordCount + 1
        );
        // 5. При первом создании overflow‑страницы инициируем split.
        if (overflowHappened) {
            performSplit();
        }
    }

    @Override
    public List<TID> search(Comparable<?> key) {
        if (key == null) {
            return List.of();
        }

        int hash = hashFunction(key);
        int bucket = computeBucket(hash);

        List<TID> result = new ArrayList<>();

        int pageId = primaryPageId(bucket);
        while (pageId != -1) {
            BucketPage page = readBucketPage(pageId);
            if (page == null) {
                break;
            }
            for (BucketRecord record : page.records) {
                @SuppressWarnings("unchecked")
                Comparable<Object> recKey = (Comparable<Object>) record.key;
                @SuppressWarnings("unchecked")
                Comparable<Object> searchKey = (Comparable<Object>) key;
                if (record.hash == hash && recKey.compareTo(searchKey) == 0) {
                    result.add(record.tid);
                }
            }
            pageId = page.nextOverflowPageId;
        }
        return result;
    }

    @Override
    public List<TID> scanAll() {
        List<TID> allResults = new ArrayList<>();

        for (int bucket = 0; bucket <= metaPage.maxBucket; bucket++) {
            int pageId = primaryPageId(bucket);
            while (pageId != -1) {
                BucketPage page = readBucketPage(pageId);
                if (page == null) {
                    break;
                }
                for (BucketRecord record : page.records) {
                    allResults.add(record.tid);
                }
                pageId = page.nextOverflowPageId;
            }
        }
        return allResults;
    }

    @Override
    public String getName() {
        return indexName;
    }

    @Override
    public String getColumnName() {
        return columnName;
    }

    @Override
    public IndexType getType() {
        return IndexType.HASH;
    }

    @Override
    public int getNumBuckets() {
        return metaPage.numBuckets;
    }

    @Override
    public long getRecordCount() {
        return metaPage.recordCount;
    }

    @Override
    public int getMaxBucket() {
        return metaPage.maxBucket;
    }

    // ===== ВСПОМОГАТЕЛЬНЫЕ МЕТОДЫ =====

    /**
     * Функция хеширования.
     * Конвертирует ключ в 32-битное целое число.
     */
    private int hashFunction(Comparable<?> key) {
        // Для большинства типов достаточно опираться на встроенный hashCode().
        // Дополнительно нормализуем знак, чтобы не получать отрицательные бакеты.
        return key.hashCode() & 0x7FFFFFFF;
    }

    /**
     * Вычисление номера бакета по хешу.
     * Использует маски (lowmask, highmask) для поддержки линейного хеширования.
     * <p>
     * Формула (из семинара 7):
     * bucket = hash & highmask
     * if (bucket > maxBucket):
     * bucket = hash & lowmask
     */
    private int computeBucket(int hash) {
        // Классическая формула линейного хеширования:
        // bucket = hash & highmask
        // if (bucket > maxBucket) bucket = hash & lowmask
        int bucket = hash & metaPage.highmask;
        if (bucket > metaPage.maxBucket) {
            bucket = hash & metaPage.lowmask;
        }
        return bucket;
    }

    /**
     * Раскол бакета (split).
     * Вызывается, когда индекс переполнен.
     */
    private void performSplit() {
        // 1. Бакет, подлежащий расколу.
        int bucketToSplit = metaPage.splitPointer;

        // 2. Собираем все записи из цепочки страниц этого бакета и очищаем её.
        int pageId = primaryPageId(bucketToSplit);
        List<BucketRecord> toRehash = new ArrayList<>();
        while (pageId != -1) {
            BucketPage page = readBucketPage(pageId);
            if (page == null) {
                break;
            }
            toRehash.addAll(page.records);
            int next = page.nextOverflowPageId;
            bucketCache.remove(pageId);
            pageId = next;
        }

        // 3. Обновляем метаданные линейного хеширования.
        int newNumBuckets = metaPage.numBuckets + 1;
        int newMaxBucket = metaPage.maxBucket + 1;

        int newLowmask = metaPage.lowmask;
        int newHighmask = metaPage.highmask;
        int newSplitPointer = metaPage.splitPointer + 1;

        // Первый split после степени двойки: увеличиваем highmask.
        if (metaPage.highmask == metaPage.lowmask) {
            newHighmask = (metaPage.lowmask << 1) | 1;
        }

        // Когда splitPointer прошёл все "старые" бакеты (0..lowmask),
        // завершаем цикл расширения: все бакеты уже "перешли" под highmask.
        if (newSplitPointer > metaPage.lowmask) {
            newSplitPointer = 0;
            newLowmask = newHighmask;
        }

        metaPage = new MetaPage(
                newNumBuckets,
                newMaxBucket,
                newLowmask,
                newHighmask,
                newSplitPointer,
                metaPage.recordCount
        );

        // 4. Создаём чистые первичные страницы для старого и нового бакетов.
        int primaryOldId = primaryPageId(bucketToSplit);
        bucketCache.put(primaryOldId, new BucketPage(primaryOldId));

        int primaryNewId = primaryPageId(newMaxBucket);
        bucketCache.put(primaryNewId, new BucketPage(primaryNewId));

        // 5. Распределяем записи между бакетами согласно новой функции computeBucket().
        for (BucketRecord record : toRehash) {
            int b = computeBucket(record.hash);
            insertIntoBucket(b, record, false);
        }
    }

    /**
     * Структура первичной страницы или overflow-страницы бакета.
     */
    private static class BucketPage {
        final int pageId;
        int nextOverflowPageId = -1;  // ID следующей overflow-страницы (-1 если нет)
        final List<BucketRecord> records = new ArrayList<>();  // Упорядочены по hash_code

        BucketPage(int pageId) {
            this.pageId = pageId;
        }
    }

    /**
     * Запись в bucket: (hash, TID).
     */
    private record BucketRecord(
            Comparable<?> key, // исходный ключ (для разрешения коллизий)
            int hash,          // 32-битный хеш ключа
            TID tid            // Адрес строки в таблице
    ) {
    }

    // ===== МЕТОДЫ ДЛЯ РАБОТЫ С ДИСКОМ =====

    private BucketPage readBucketPage(int bucketId) {
        return bucketCache.get(bucketId);
    }

    private void writeBucketPage(int bucketId, BucketPage page) {
        bucketCache.put(bucketId, page);
    }

    private BucketPage readOverflowPage(int pageId) {
        return bucketCache.get(pageId);
    }

    private void writeOverflowPage(int pageId, BucketPage page) {
        bucketCache.put(pageId, page);
    }

    private int allocateNewPage() {
        int id = nextPageId;
        nextPageId++;
        return id;
    }

    /**
     * Определить pageId первичной страницы для бакета.
     */
    private int primaryPageId(int bucketId) {
        return bucketId + 1;
    }

    /**
     * Вставить запись в цепочку страниц указанного бакета.
     *
     * @param bucketId          логический номер бакета
     * @param record            вставляемая запись
     * @param allowSplitTrigger если true — при создании первой overflow‑страницы
     *                          возвращает true (для вызова performSplit)
     * @return true, если была создана новая overflow‑страница
     */
    private boolean insertIntoBucket(int bucketId, BucketRecord record, boolean allowSplitTrigger) {
        int pageId = primaryPageId(bucketId);
        BucketPage page = readBucketPage(pageId);
        if (page == null) {
            page = new BucketPage(pageId);
            writeBucketPage(pageId, page);
        }

        while (true) {
            if (page.records.size() < MAX_RECORDS_PER_PAGE) {
                page.records.add(record);
                writeBucketPage(page.pageId, page);
                return false;
            }
            if (page.nextOverflowPageId == -1) {
                int newPageId = allocateNewPage();
                BucketPage overflow = new BucketPage(newPageId);
                page.nextOverflowPageId = newPageId;
                writeBucketPage(page.pageId, page);
                writeOverflowPage(newPageId, overflow);
                overflow.records.add(record);
                writeOverflowPage(newPageId, overflow);
                return allowSplitTrigger;
            } else {
                BucketPage next = readOverflowPage(page.nextOverflowPageId);
                if (next == null) {
                    int newPageId = allocateNewPage();
                    next = new BucketPage(newPageId);
                    writeOverflowPage(newPageId, next);
                    page.nextOverflowPageId = newPageId;
                    writeBucketPage(page.pageId, page);
                }
                page = next;
            }
        }
    }
}
