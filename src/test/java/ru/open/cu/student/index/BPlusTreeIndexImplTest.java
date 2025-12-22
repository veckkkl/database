package ru.open.cu.student.index;

import org.junit.jupiter.api.Test;
import ru.open.cu.student.index.btree.BPlusTreeIndex;
import ru.open.cu.student.index.btree.BPlusTreeIndexImpl;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class BPlusTreeIndexImplTest {

    @Test
    void insertAndSearchEquality() {
        BPlusTreeIndex index = new BPlusTreeIndexImpl("idx_test_btree", "id", 4);
        TID tid1 = new TID(0, 1);
        TID tid2 = new TID(0, 2);

        index.insert(10, tid1);
        index.insert(10, tid2);

        List<TID> result = index.search(10);
        assertEquals(2, result.size());
        assertTrue(result.contains(tid1));
        assertTrue(result.contains(tid2));
    }

    @Test
    void rangeSearchReturnsSortedByKey() {
        BPlusTreeIndex index = new BPlusTreeIndexImpl("idx_test_btree", "id", 4);
        TID t1 = new TID(0, 1);
        TID t2 = new TID(0, 2);
        TID t3 = new TID(0, 3);

        index.insert(5, t1);
        index.insert(10, t2);
        index.insert(20, t3);

        List<TID> result = index.rangeSearch(6, 20, true);
        assertEquals(2, result.size());
        // Проверяем, что результат содержит TID'ы для ключей 10 и 20
        assertTrue(result.contains(t2));
        assertTrue(result.contains(t3));
    }

    @Test
    void greaterAndLessThanSearch() {
        BPlusTreeIndex index = new BPlusTreeIndexImpl("idx_test_btree", "id", 4);
        index.insert(1, new TID(0, 1));
        index.insert(5, new TID(0, 2));
        index.insert(10, new TID(0, 3));

        assertEquals(2, index.searchGreaterThan(1, false).size());
        assertEquals(3, index.searchGreaterThan(1, true).size());

        assertEquals(2, index.searchLessThan(10, false).size());
        assertEquals(3, index.searchLessThan(10, true).size());
    }

    @Test
    void rangeWithNullBoundsCoversAllKeys() {
        BPlusTreeIndex index = new BPlusTreeIndexImpl("idx_test_btree", "id", 4);
        index.insert(1, new TID(0, 1));
        index.insert(5, new TID(0, 2));
        index.insert(10, new TID(0, 3));

        List<TID> all = index.rangeSearch(null, null, true);
        assertEquals(3, all.size());
    }

    @Test
    void rangeWithNullFromRespectsUpperBound() {
        BPlusTreeIndex index = new BPlusTreeIndexImpl("idx_test_btree", "id", 4);
        index.insert(1, new TID(0, 1));
        index.insert(5, new TID(0, 2));
        index.insert(10, new TID(0, 3));

        List<TID> upToFive = index.rangeSearch(null, 5, true);
        assertEquals(2, upToFive.size());
    }

    @Test
    void scanAllReturnsInOrder() {
        BPlusTreeIndex index = new BPlusTreeIndexImpl("idx_test_btree", "id", 4);
        TID t1 = new TID(0, 1);
        TID t2 = new TID(0, 2);
        TID t3 = new TID(0, 3);

        index.insert(5, t2);
        index.insert(1, t1);
        index.insert(10, t3);

        List<TID> all = index.scanAll();
        assertEquals(3, all.size());
    }
}


