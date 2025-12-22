package ru.open.cu.student.planner.node;

import ru.open.cu.student.ast.TargetEntry;
import java.util.List;

public class ProjectNode extends LogicalPlanNode {
    private final LogicalPlanNode child;
    private final List<TargetEntry> targets;
    public ProjectNode(LogicalPlanNode child, List<TargetEntry> targets) {
        super("Project");
        this.child = child;
        this.targets = targets;
    }
    public LogicalPlanNode getChild() {
        return child;
    }
    public List<TargetEntry> getTargets() {
        return targets;
    }
    @Override
    public String prettyPrint(String indent) {
        return indent + "Project(" + targets + ")\n" + child.prettyPrint(indent + "  ");
    }
}