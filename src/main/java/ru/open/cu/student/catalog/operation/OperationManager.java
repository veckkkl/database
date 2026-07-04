package ru.open.cu.student.catalog.operation;

import ru.open.cu.student.catalog.model.TableDefinition;
import ru.open.cu.student.index.TID;

import java.util.List;

public interface OperationManager {

    TID insert(String tableName, List<Object> values);

    List<List<Object>> select(String tableName, List<String> columnNames);

    List<Object> fetchByTid(TableDefinition table, TID tid);

    void flushAll();

}
