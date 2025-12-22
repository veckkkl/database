package ru.open.cu.student.index.btree;

import ru.open.cu.student.index.Index;
import ru.open.cu.student.index.TID;

import java.util.List;

/**
 * интерфейс B+-Tree индекса
 * <p>
 * поддерживает:
 * - O(log n) поиск по равенству
 * - O(log n + k) range-запросы
 * - упорядоченный обход (для сортировки)
 * - гарантированная сбалансированность
 * <p>
 * отличие от обычного B-Tree:
 * - все данные хранятся в листьях
 * - листья связаны двусвязным списком
 * - внутренние узлы содержат только навигационные ключи
 */
public interface BPlusTreeIndex extends Index {
    /**
     * поиск точного совпадения
     * @return список TID'ов для ключа
     */
    List<TID> search(Comparable<?> key);

    /**
     * Range search: все ключи в диапазоне [from, to]
     *
     * @param inclusive если true — оба конца включены
     * @return упорядоченный список TID'ов
     */
    List<TID> rangeSearch(Comparable<?> from, Comparable<?> to, boolean inclusive);

    /**
     * все ключи > value (или >= )
     */
    List<TID> searchGreaterThan(Comparable<?> value, boolean inclusive);

    /**
     * все ключи < value (или <= )
     */
    List<TID> searchLessThan(Comparable<?> value, boolean inclusive);

    /**
     * полное сканирование в упорядоченном порядке
     */
    List<TID> scanAll();

    /**
     * высота дерева (1 для одного листа, 2 для корня + листья, и т.д.)
     */
    int getHeight();

    /**
     * порядок дерева (M, branching factor).
     */
    int getOrder();
}
