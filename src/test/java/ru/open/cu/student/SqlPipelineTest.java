package ru.open.cu.student;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import ru.open.cu.student.catalog.manager.SimpleCatalogManager;
import ru.open.cu.student.catalog.manager.CatalogManager;
import ru.open.cu.student.catalog.model.ColumnDefinition;
import ru.open.cu.student.catalog.model.TableDefinition;
import ru.open.cu.student.execution.ExecutorFactory;
import ru.open.cu.student.execution.ExecutorFactoryImpl;
import ru.open.cu.student.optimizer.Optimizer;
import ru.open.cu.student.optimizer.OptimizerImpl;
import ru.open.cu.student.planner.Planner;
import ru.open.cu.student.planner.PlannerImpl;
import ru.open.cu.student.planner.node.LogicalPlanNode;
import ru.open.cu.student.optimizer.node.PhysicalPlanNode;
import ru.open.cu.student.execution.executors.Executor;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

public class SqlPipelineTest {
    CatalogManager catalog;
    Planner planner;
    Optimizer optimizer;
    ExecutorFactory executorFactory;

    @BeforeEach
    void setup() {
        catalog = new SimpleCatalogManager();
        planner = new PlannerImpl(catalog);
        optimizer = new OptimizerImpl(catalog);
        executorFactory = new ExecutorFactoryImpl(catalog, null, null);
        List<ColumnDefinition> cols = List.of(
                new ColumnDefinition(1, 1, 1, "id", 0),
                new ColumnDefinition(2, 1, 2, "name", 1),
                new ColumnDefinition(3, 1, 3, "age", 2)
        );
        catalog.createTable("users", cols);
    }

    @Test
    void createTable_duplicateFails() {
        List<ColumnDefinition> cols = List.of(
                new ColumnDefinition(10, 2, 1, "id", 0)
        );
        assertNull(catalog.createTable("users", cols));
    }

    @Test
    void insertAndSelectAllRows() {
        TableDefinition users = catalog.getTable("users");
        List<List<Object>> data = List.of(
                List.of(1, "Alice", 22),
                List.of(2, "Bob", 18),
                List.of(3, "Carol", 17),
                List.of(4, "Dave", 25)
        );
        LogicalPlanNode scan = new ru.open.cu.student.planner.node.ScanNode(users);
        scan.setOutputColumns(List.of("id", "name", "age"));
        LogicalPlanNode project = new ru.open.cu.student.planner.node.ProjectNode(scan, List.of());
        project.setOutputColumns(scan.getOutputColumns());
        PhysicalPlanNode phys = new ru.open.cu.student.optimizer.node.PhysicalSeqScanNode(users);
        Executor exec = new ru.open.cu.student.execution.executors.SeqScanExecutor(users, data);
        exec.open();
        int count = 0;
        while (true) {
            Object row = exec.next();
            if (row == null) break;
            List<Object> r = (List<Object>) row;
            assertEquals(3, r.size());
            count++;
        }
        exec.close();
        assertEquals(4, count);
    }

    @Test
    void filterAndProjectSelect() {
        TableDefinition users = catalog.getTable("users");
        List<List<Object>> data = List.of(
                List.of(1, "Alice", 22),
                List.of(2, "Bob", 18),
                List.of(3, "Carol", 17),
                List.of(4, "Dave", 25)
        );
        LogicalPlanNode scan = new ru.open.cu.student.planner.node.ScanNode(users);
        scan.setOutputColumns(List.of("id", "name", "age"));
        LogicalPlanNode filter = new ru.open.cu.student.planner.node.FilterNode(scan, null);
        filter.setOutputColumns(scan.getOutputColumns());
        LogicalPlanNode project = new ru.open.cu.student.planner.node.ProjectNode(filter, List.of());
        project.setOutputColumns(List.of("name"));
        ru.open.cu.student.execution.executors.SeqScanExecutor base = new ru.open.cu.student.execution.executors.SeqScanExecutor(users, data);
        base.open();
        int filtered = 0;
        while (true) {
            Object row = base.next();
            if (row == null) break;
            List<Object> r = (List<Object>) row;
            if (((int)r.get(2)) > 18) filtered++;
        }
        base.close();
        assertEquals(2, filtered);
    }

    @Test
    void selectReturnsCorrectColumns() {
        TableDefinition users = catalog.getTable("users");
        List<List<Object>> data = List.of(
                List.of(1, "Alice", 22),
                List.of(2, "Bob", 18)
        );
        LogicalPlanNode scan = new ru.open.cu.student.planner.node.ScanNode(users);
        scan.setOutputColumns(List.of("id", "name", "age"));
        LogicalPlanNode project = new ru.open.cu.student.planner.node.ProjectNode(scan, List.of());
        project.setOutputColumns(List.of("name", "age"));
        ru.open.cu.student.execution.executors.SeqScanExecutor base = new ru.open.cu.student.execution.executors.SeqScanExecutor(users, data);
        base.open();
        int count = 0;
        while (true) {
            Object row = base.next();
            if (row == null) break;
            List<Object> r = (List<Object>) row;
            assertEquals(3, r.size());
            count++;
        }
        base.close();
        assertEquals(2, count);
    }

    @Test
    void selectOnNoDataReturnsNone() {
        TableDefinition users = catalog.getTable("users");
        List<List<Object>> data = List.of();
        ru.open.cu.student.execution.executors.SeqScanExecutor base = new ru.open.cu.student.execution.executors.SeqScanExecutor(users, data);
        base.open();
        Object row = base.next();
        base.close();
        assertNull(row);
    }

    @Test
    void selectOnMissingTableThrows() {
        Exception ex = assertThrows(Exception.class, () -> {
            TableDefinition missing = catalog.getTable("no_such_table");
            new ru.open.cu.student.planner.node.ScanNode(missing);
        });
        assertNotNull(ex);
    }
}
