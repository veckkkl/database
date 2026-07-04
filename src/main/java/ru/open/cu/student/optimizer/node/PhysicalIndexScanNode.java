package ru.open.cu.student.optimizer.node;

import ru.open.cu.student.catalog.model.TableDefinition;
import ru.open.cu.student.index.IndexType;
import ru.open.cu.student.index.btree.BPlusTreeIndex;
import ru.open.cu.student.index.hash.HashIndex;

/**
 * Минимальный физический план для index-scan.
 *
 * В полном решении такой узел должен строиться оптимизатором на основе
 * логического плана и статистики, но для целей ДЗ достаточно хранить
 * необходимые параметры.
 */
public class PhysicalIndexScanNode extends PhysicalPlanNode {

    private final String indexName;
    private final String tableName;
    private final IndexType indexType;

    private final Comparable<?> value;
    private final Comparable<?> rangeFrom;
    private final Comparable<?> rangeTo;
    private final boolean hasRange;
    private final boolean rangeInclusive;
    private final String reason;

    // Необходимые объекты выполнения (для упрощённой интеграции без системного каталога индексов)
    private final HashIndex hashIndex;
    private final BPlusTreeIndex bTreeIndex;
    private final TableDefinition table;
    private final java.util.List<java.util.List<Object>> buffer;

    public PhysicalIndexScanNode(String indexName,
                                 String tableName,
                                 IndexType indexType,
                                 Comparable<?> value) {
        super("PhysicalIndexScan");
        this.indexName = indexName;
        this.tableName = tableName;
        this.indexType = indexType;
        this.value = value;
        this.rangeFrom = null;
        this.rangeTo = null;
        this.hasRange = false;
        this.rangeInclusive = true;
        this.reason = null;

        this.hashIndex = null;
        this.bTreeIndex = null;
        this.table = null;
        this.buffer = null;
    }

    public PhysicalIndexScanNode(String indexName,
                                 String tableName,
                                 IndexType indexType,
                                 Comparable<?> rangeFrom,
                                 Comparable<?> rangeTo) {
        super("PhysicalIndexScan");
        this.indexName = indexName;
        this.tableName = tableName;
        this.indexType = indexType;
        this.value = null;
        this.rangeFrom = rangeFrom;
        this.rangeTo = rangeTo;
        this.hasRange = true;
        this.rangeInclusive = true;
        this.reason = null;

        this.hashIndex = null;
        this.bTreeIndex = null;
        this.table = null;
        this.buffer = null;
    }

    public PhysicalIndexScanNode(HashIndex index,
                                 TableDefinition table,
                                 java.util.List<java.util.List<Object>> buffer,
                                 Comparable<?> value) {
        super("PhysicalIndexScan");
        this.indexName = index.getName();
        this.tableName = table.getName();
        this.indexType = IndexType.HASH;
        this.value = value;
        this.rangeFrom = null;
        this.rangeTo = null;
        this.hasRange = false;
        this.rangeInclusive = true;
        this.reason = null;
        this.hashIndex = index;
        this.bTreeIndex = null;
        this.table = table;
        this.buffer = buffer;
    }

    public PhysicalIndexScanNode(BPlusTreeIndex index,
                                 TableDefinition table,
                                 java.util.List<java.util.List<Object>> buffer,
                                 Comparable<?> from,
                                 Comparable<?> to) {
        super("PhysicalIndexScan");
        this.indexName = index.getName();
        this.tableName = table.getName();
        this.indexType = IndexType.BTREE;
        this.value = null;
        this.rangeFrom = from;
        this.rangeTo = to;
        this.hasRange = true;
        this.rangeInclusive = true;
        this.reason = null;
        this.hashIndex = null;
        this.bTreeIndex = index;
        this.table = table;
        this.buffer = buffer;
    }

    public PhysicalIndexScanNode(String indexName,
                                 String tableName,
                                 IndexType indexType,
                                 Comparable<?> rangeFrom,
                                 Comparable<?> rangeTo,
                                 boolean rangeInclusive,
                                 String reason) {
        super("PhysicalIndexScan");
        this.indexName = indexName;
        this.tableName = tableName;
        this.indexType = indexType;
        this.value = null;
        this.rangeFrom = rangeFrom;
        this.rangeTo = rangeTo;
        this.hasRange = true;
        this.rangeInclusive = rangeInclusive;
        this.reason = reason;
        this.hashIndex = null;
        this.bTreeIndex = null;
        this.table = null;
        this.buffer = null;
    }

    public PhysicalIndexScanNode(String indexName,
                                 String tableName,
                                 IndexType indexType,
                                 Comparable<?> value,
                                 String reason) {
        super("PhysicalIndexScan");
        this.indexName = indexName;
        this.tableName = tableName;
        this.indexType = indexType;
        this.value = value;
        this.rangeFrom = null;
        this.rangeTo = null;
        this.hasRange = false;
        this.rangeInclusive = true;
        this.reason = reason;
        this.hashIndex = null;
        this.bTreeIndex = null;
        this.table = null;
        this.buffer = null;
    }

    public String getIndexName() {
        return indexName;
    }

    public String getTableName() {
        return tableName;
    }

    public IndexType getIndexType() {
        return indexType;
    }

    public boolean hasRange() {
        return hasRange;
    }

    public Comparable<?> getValue() {
        return value;
    }

    public Comparable<?> getRangeFrom() {
        return rangeFrom;
    }

    public Comparable<?> getRangeTo() {
        return rangeTo;
    }

    public boolean hasHashIndex() {
        return hashIndex != null;
    }

    public boolean hasBTreeIndex() {
        return bTreeIndex != null;
    }

    public boolean isRangeInclusive() {
        return rangeInclusive;
    }

    public String getReason() {
        return reason;
    }

    public HashIndex getHashIndex() {
        return hashIndex;
    }

    public BPlusTreeIndex getBTreeIndex() {
        return bTreeIndex;
    }

    public TableDefinition getTable() {
        return table;
    }

    public java.util.List<java.util.List<Object>> getBuffer() {
        return buffer;
    }

    @Override
    public String prettyPrint(String indent) {
        StringBuilder sb = new StringBuilder();
        sb.append(indent)
                .append("PhysicalIndexScan(")
                .append("index=").append(indexName)
                .append(", type=").append(indexType)
                .append(", table=").append(tableName);
        if (hasRange) {
            sb.append(", from=").append(rangeFrom)
                    .append(", to=").append(rangeTo)
                    .append(", inclusive=").append(rangeInclusive);
        } else {
            sb.append(", value=").append(value);
        }
        if (reason != null) {
            sb.append(", reason=").append(reason);
        }
        sb.append(")\n");
        return sb.toString();
    }
}


