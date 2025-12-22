package ru.open.cu.student.optimizer;


import ru.open.cu.student.optimizer.node.PhysicalCreateNode;
import ru.open.cu.student.optimizer.node.PhysicalInsertNode;
import ru.open.cu.student.optimizer.node.PhysicalPlanNode;
import ru.open.cu.student.planner.node.CreateTableNode;
import ru.open.cu.student.planner.node.InsertNode;
import ru.open.cu.student.planner.node.LogicalPlanNode;

public class OptimizerImpl implements Optimizer {

    @Override
    public PhysicalPlanNode optimize(LogicalPlanNode logicalPlan) {

        // --- CREATE TABLE ---
        if (logicalPlan instanceof CreateTableNode ln) {
            return new PhysicalCreateNode(ln.getTableDefinition());

            // --- INSERT ---
        } else if (logicalPlan instanceof InsertNode ln) {
            return new PhysicalInsertNode(ln.getTableDefinition(), ln.getValues());

        } else if (logicalPlan instanceof ru.open.cu.student.planner.node.ProjectNode ln) {
            var child = optimize(ln.getChild());
            return new ru.open.cu.student.optimizer.node.PhysicalProjectNode(child, ln.getTargets());
        } else if (logicalPlan instanceof ru.open.cu.student.planner.node.FilterNode ln) {
            var child = optimize(ln.getChild());
            return new ru.open.cu.student.optimizer.node.PhysicalFilterNode(child, ln.getPredicate());
        } else if (logicalPlan instanceof ru.open.cu.student.planner.node.ScanNode ln) {
            return new ru.open.cu.student.optimizer.node.PhysicalSeqScanNode(ln.getTable());
        }

        throw new UnsupportedOperationException(
                "Unsupported logical node type: " + logicalPlan.getClass().getSimpleName()
        );
    }
}