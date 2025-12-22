package ru.open.cu.student.execution.executors;


import ru.open.cu.student.catalog.model.TableDefinition;
import ru.open.cu.student.catalog.operation.OperationManager;
import ru.open.cu.student.ast.AConst;
import ru.open.cu.student.ast.Expr;

import java.util.List;

/**
 * Исполнитель для операции INSERT INTO table VALUES ().
 * получает объект table и конкретные значения
 */
public class InsertExecutor implements Executor {

    private final OperationManager operationManager;
    private final TableDefinition tableDefinition;
    private final List<Expr> values;

    public InsertExecutor(OperationManager operationManager, TableDefinition tableDefinition, List<Expr> values) {
        this.operationManager = operationManager;
        this.tableDefinition = tableDefinition;
        this.values = values;
    }

    @Override
    public void open() { }

    @Override
    public Object next() {
        // преобразуем expr в object (предполагаем AConst)
        List<Object> rowValues = values.stream()
                .map(expr -> ((AConst) expr).value)
                .toList();

        operationManager.insert(tableDefinition.getName(), rowValues);

        return null;
    }

    @Override
    public void close() { }
}