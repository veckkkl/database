package ru.open.cu.student.index;

import org.junit.jupiter.api.Test;
import ru.open.cu.student.index.hash.HashIndex;
import ru.open.cu.student.index.hash.HashIndexImpl;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class HashIndexImplTest {

    @Test
    void insertAndSearchSingleKey() {
        HashIndex index = new HashIndexImpl("idx_test", "id");
        TID tid = new TID(0, 1);

        index.insert(42, tid);

        List<TID> result = index.search(42);
        assertEquals(1, result.size());
        assertEquals(tid, result.get(0));
        assertEquals(1L, index.getRecordCount());
    }

    @Test
    void searchUnknownKeyReturnsEmptyList() {
        HashIndex index = new HashIndexImpl("idx_test", "id");
        index.insert(1, new TID(0, 1));

        List<TID> result = index.search(999);
        assertNotNull(result);
        assertTrue(result.isEmpty());
    }

    @Test
    void scanAllReturnsAllInsertedTids() {
        HashIndex index = new HashIndexImpl("idx_test", "id");
        index.insert(1, new TID(0, 1));
        index.insert(2, new TID(0, 2));
        index.insert(3, new TID(0, 3));

        List<TID> all = index.scanAll();
        assertEquals(3, all.size());
    }

    @Test
    void collisionsStayInSameBucketAndAreAllReturned() {
        HashIndex index = new HashIndexImpl("idx_test", "id");
        TID tid1 = new TID(0, 1);
        TID tid2 = new TID(0, 2);
        // одинаковые ключи гарантированно попадают в один и тот же бакет
        index.insert(7, tid1);
        index.insert(7, tid2);

        List<TID> result = index.search(7);
        assertEquals(2, result.size());
        assertTrue(result.contains(tid1));
        assertTrue(result.contains(tid2));
    }

    @Test
    void splitIncreasesBucketCountAndKeepsSearchCorrect() {
        HashIndex index = new HashIndexImpl("idx_test", "id");
        // Заполняем один и тот же бакет большим количеством значений,
        // чтобы гарантировать создание overflow и split.
        for (int i = 0; i < 500; i++) {
            index.insert(i, new TID(0, i));
        }

        assertTrue(index.getNumBuckets() >= 16);

        // Проверяем, что поиск по нескольким ключам по‑прежнему корректен.
        List<TID> r1 = index.search(10);
        List<TID> r2 = index.search(100);
        assertFalse(r1.isEmpty());
        assertFalse(r2.isEmpty());
    }
}



