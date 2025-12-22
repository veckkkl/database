package ru.open.cu.student.optimizer.node;

import ru.open.cu.student.ast.TargetEntry;
import java.util.List;

public class PhysicalProjectNode extends PhysicalPlanNode {
    private final PhysicalPlanNode child;
    private final List<TargetEntry> targets;
    public PhysicalProjectNode(PhysicalPlanNode child, List<TargetEntry> targets) {
        super("PhysicalProject");
        this.child = child;
        this.targets = targets;
    }
    public PhysicalPlanNode getChild() {
        return child;
    }
    public List<TargetEntry> getTargets() {
        return targets;
    }
    @Override
    public String prettyPrint(String indent) {
        return indent + "PhysicalProject(" + targets + ")\n" + child.prettyPrint(indent + "  ");
    }
}