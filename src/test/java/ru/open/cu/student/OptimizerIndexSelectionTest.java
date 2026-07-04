package ru.open.cu.student;

import org.junit.jupiter.api.Test;
import ru.open.cu.student.catalog.manager.CatalogManager;
import ru.open.cu.student.catalog.manager.SimpleCatalogManager;
import ru.open.cu.student.catalog.model.ColumnDefinition;
import ru.open.cu.student.index.IndexType;
import ru.open.cu.student.lexer.DefaultLexer;
import ru.open.cu.student.optimizer.Optimizer;
import ru.open.cu.student.optimizer.OptimizerImpl;
import ru.open.cu.student.optimizer.node.PhysicalIndexScanNode;
import ru.open.cu.student.optimizer.node.PhysicalPlanNode;
import ru.open.cu.student.parser.DefaultParser;
import ru.open.cu.student.parser.nodes.AstNode;
import ru.open.cu.student.planner.Planner;
import ru.open.cu.student.planner.PlannerImpl;
import ru.open.cu.student.planner.node.LogicalPlanNode;
import ru.open.cu.student.semantic.DefaultSemanticAnalyzer;
import ru.open.cu.student.semantic.QueryTree;
import ru.open.cu.student.semantic.SemanticToAstConverter;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class OptimizerIndexSelectionTest {

    @Test
    void equalityPredicateSelectsHashIndex() {
        CatalogManager catalog = new SimpleCatalogManager();
        catalog.createTable("users", List.of(
                new ColumnDefinition(1, 1, 1, "id", 0),
                new ColumnDefinition(2, 1, 2, "name", 1)
        ));
        catalog.createIndex("idx_users_id", "users", "id", IndexType.HASH, "idx_users_id.idx");

        PhysicalPlanNode plan = plan("SELECT * FROM users WHERE id = 1;", catalog);
        PhysicalIndexScanNode indexScan = findIndexScan(plan);

        assertNotNull(indexScan);
        assertEquals(IndexType.HASH, indexScan.getIndexType());
        assertEquals("idx_users_id", indexScan.getIndexName());
        assertFalse(indexScan.hasRange());
    }

    @Test
    void rangePredicateSelectsBtreeIndex() {
        CatalogManager catalog = new SimpleCatalogManager();
        catalog.createTable("users", List.of(
                new ColumnDefinition(1, 1, 1, "id", 0),
                new ColumnDefinition(2, 1, 1, "age", 1)
        ));
        catalog.createIndex("idx_users_age", "users", "age", IndexType.BTREE, "idx_users_age.idx");

        PhysicalPlanNode plan = plan("SELECT * FROM users WHERE age >= 18;", catalog);
        PhysicalIndexScanNode indexScan = findIndexScan(plan);

        assertNotNull(indexScan);
        assertEquals(IndexType.BTREE, indexScan.getIndexType());
        assertEquals("idx_users_age", indexScan.getIndexName());
        assertTrue(indexScan.hasRange());
        assertEquals(18L, indexScan.getRangeFrom());
        assertNull(indexScan.getRangeTo());
        assertTrue(indexScan.isRangeInclusive());
    }

    private PhysicalPlanNode plan(String sql, CatalogManager catalog) {
        DefaultLexer lexer = new DefaultLexer();
        DefaultParser parser = new DefaultParser();
        DefaultSemanticAnalyzer semantic = new DefaultSemanticAnalyzer();
        Planner planner = new PlannerImpl(catalog);
        Optimizer optimizer = new OptimizerImpl(catalog);

        AstNode ast = parser.parse(lexer.tokenize(sql));
        QueryTree semanticTree = semantic.analyze(ast, catalog);
        ru.open.cu.student.ast.QueryTree astTree = SemanticToAstConverter.toAstQueryTree(semanticTree);
        LogicalPlanNode logicalPlan = planner.plan(astTree);
        return optimizer.optimize(logicalPlan);
    }

    private PhysicalIndexScanNode findIndexScan(PhysicalPlanNode node) {
        if (node instanceof PhysicalIndexScanNode index) {
            return index;
        }
        if (node instanceof ru.open.cu.student.optimizer.node.PhysicalProjectNode proj) {
            return findIndexScan(proj.getChild());
        }
        if (node instanceof ru.open.cu.student.optimizer.node.PhysicalFilterNode filter) {
            return findIndexScan(filter.getChild());
        }
        return null;
    }
}
