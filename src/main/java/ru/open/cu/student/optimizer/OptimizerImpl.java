package ru.open.cu.student.optimizer;


import ru.open.cu.student.ast.AConst;
import ru.open.cu.student.ast.AExpr;
import ru.open.cu.student.ast.ColumnRef;
import ru.open.cu.student.ast.Expr;
import ru.open.cu.student.catalog.manager.CatalogManager;
import ru.open.cu.student.catalog.model.IndexDefinition;
import ru.open.cu.student.catalog.model.TableDefinition;
import ru.open.cu.student.index.IndexType;
import ru.open.cu.student.optimizer.node.PhysicalCreateIndexNode;
import ru.open.cu.student.optimizer.node.PhysicalCreateNode;
import ru.open.cu.student.optimizer.node.PhysicalInsertNode;
import ru.open.cu.student.optimizer.node.PhysicalPlanNode;
import ru.open.cu.student.planner.node.CreateIndexNode;
import ru.open.cu.student.planner.node.CreateTableNode;
import ru.open.cu.student.planner.node.InsertNode;
import ru.open.cu.student.planner.node.LogicalPlanNode;
import ru.open.cu.student.planner.node.ScanNode;

public class OptimizerImpl implements Optimizer {

    private static final double SELECTIVITY_EQUALITY = 0.10;
    private static final double SELECTIVITY_RANGE = 0.30;

    private final CatalogManager catalogManager;

    public OptimizerImpl(CatalogManager catalogManager) {
        this.catalogManager = catalogManager;
    }

    public OptimizerImpl() {
        this(null);
    }

    @Override
    public PhysicalPlanNode optimize(LogicalPlanNode logicalPlan) {

        // --- CREATE TABLE ---
        if (logicalPlan instanceof CreateTableNode ln) {
            return new PhysicalCreateNode(ln.getTableDefinition());

            // --- INSERT ---
        } else if (logicalPlan instanceof CreateIndexNode ln) {
            return new PhysicalCreateIndexNode(
                    ln.getTable(),
                    ln.getColumn(),
                    ln.getIndexName(),
                    ln.getIndexType()
            );
            // --- INSERT ---
        } else if (logicalPlan instanceof InsertNode ln) {
            return new PhysicalInsertNode(ln.getTableDefinition(), ln.getValues());

        } else if (logicalPlan instanceof ru.open.cu.student.planner.node.ProjectNode ln) {
            var child = optimize(ln.getChild());
            return new ru.open.cu.student.optimizer.node.PhysicalProjectNode(child, ln.getTargets());
        } else if (logicalPlan instanceof ru.open.cu.student.planner.node.FilterNode ln) {
            PhysicalPlanNode maybeIndex = tryIndexScan(ln);
            if (maybeIndex != null) {
                return maybeIndex;
            }
            var child = optimize(ln.getChild());
            return new ru.open.cu.student.optimizer.node.PhysicalFilterNode(child, ln.getPredicate());
        } else if (logicalPlan instanceof ru.open.cu.student.planner.node.ScanNode ln) {
            return new ru.open.cu.student.optimizer.node.PhysicalSeqScanNode(ln.getTable());
        }

        throw new UnsupportedOperationException(
                "Unsupported logical node type: " + logicalPlan.getClass().getSimpleName()
        );
    }

    private PhysicalPlanNode tryIndexScan(ru.open.cu.student.planner.node.FilterNode filter) {
        if (catalogManager == null) {
            return null;
        }
        LogicalPlanNode child = filter.getChild();
        if (!(child instanceof ScanNode scan)) {
            return null;
        }
        Expr predicate = filter.getPredicate();
        if (!(predicate instanceof AExpr expr)) {
            return null;
        }
        if (expr.op == AExpr.Op.AND || expr.op == AExpr.Op.OR) {
            return null;
        }
        PredicateMatch match = extractPredicate(expr);
        if (match == null) {
            return null;
        }
        if (!(match.value instanceof Comparable<?> comparable)) {
            return null;
        }

        IndexSelection selection = chooseIndex(scan.getTable(), match.columnName, match.op);
        if (selection == null) {
            return null;
        }

        String reason = "predicate " + match.columnName + " " + match.op + " uses " +
                selection.indexType + " index " + selection.indexName +
                " costIndex=" + String.format(java.util.Locale.ROOT, "%.2f", selection.indexCost) +
                " costSeq=" + String.format(java.util.Locale.ROOT, "%.2f", selection.seqCost) +
                " sel=" + String.format(java.util.Locale.ROOT, "%.2f", selection.selectivity);
        if (match.op == AExpr.Op.EQ) {
            return new ru.open.cu.student.optimizer.node.PhysicalIndexScanNode(
                    selection.indexName,
                    scan.getTable().getName(),
                    selection.indexType,
                    comparable,
                    reason
            );
        }
        boolean inclusive = (match.op == AExpr.Op.GE || match.op == AExpr.Op.LE);
        Comparable<?> from = null;
        Comparable<?> to = null;
        if (match.op == AExpr.Op.GT || match.op == AExpr.Op.GE) {
            from = comparable;
        } else if (match.op == AExpr.Op.LT || match.op == AExpr.Op.LE) {
            to = comparable;
        }
        return new ru.open.cu.student.optimizer.node.PhysicalIndexScanNode(
                selection.indexName,
                scan.getTable().getName(),
                selection.indexType,
                from,
                to,
                inclusive,
                reason
        );
    }

    private IndexSelection chooseIndex(TableDefinition table, String columnName, AExpr.Op op) {
        if (table == null || columnName == null) {
            return null;
        }
        IndexOptions options = resolveIndexes(table, columnName);
        IndexDefinition hash = options.hash;
        IndexDefinition btree = options.btree;
        if (hash == null && btree == null) {
            return null;
        }
        double seqCost = estimateSeqCost(table);
        if (op == AExpr.Op.EQ) {
            double selectivity = estimateSelectivity(op);
            IndexSelection hashChoice = null;
            IndexSelection btreeChoice = null;
            if (hash != null) {
                double cost = estimateIndexCost(table, selectivity);
                hashChoice = new IndexSelection(hash.getIndexName(), IndexType.HASH, cost, seqCost, selectivity);
            }
            if (btree != null) {
                double cost = estimateIndexCost(table, selectivity);
                btreeChoice = new IndexSelection(btree.getIndexName(), IndexType.BTREE, cost, seqCost, selectivity);
            }
            IndexSelection best = pickBest(hashChoice, btreeChoice);
            if (best == null || best.indexCost >= seqCost) {
                return null;
            }
            return best;
        }
        if (op == AExpr.Op.GT || op == AExpr.Op.GE || op == AExpr.Op.LT || op == AExpr.Op.LE) {
            if (btree != null) {
                double selectivity = estimateSelectivity(op);
                double cost = estimateIndexCost(table, selectivity);
                if (cost < seqCost) {
                    return new IndexSelection(btree.getIndexName(), IndexType.BTREE, cost, seqCost, selectivity);
                }
            }
        }
        return null;
    }

    private PredicateMatch extractPredicate(AExpr expr) {
        Expr left = expr.left;
        Expr right = expr.right;
        if (left instanceof ColumnRef col && right instanceof AConst constant) {
            return new PredicateMatch(col.column, expr.op, constant.value);
        }
        if (right instanceof ColumnRef col && left instanceof AConst constant) {
            AExpr.Op flipped = flip(expr.op);
            if (flipped == null) {
                return null;
            }
            return new PredicateMatch(col.column, flipped, constant.value);
        }
        return null;
    }

    private AExpr.Op flip(AExpr.Op op) {
        return switch (op) {
            case LT -> AExpr.Op.GT;
            case LE -> AExpr.Op.GE;
            case GT -> AExpr.Op.LT;
            case GE -> AExpr.Op.LE;
            case EQ -> AExpr.Op.EQ;
            case NEQ -> AExpr.Op.NEQ;
            default -> null;
        };
    }

    private record PredicateMatch(String columnName, AExpr.Op op, Object value) {
    }

    private IndexOptions resolveIndexes(TableDefinition table, String columnName) {
        IndexDefinition hash = null;
        IndexDefinition btree = null;
        for (IndexDefinition index : catalogManager.listIndexes(table)) {
            if (!index.getColumnName().equalsIgnoreCase(columnName)) {
                continue;
            }
            if (index.getIndexType() == IndexType.HASH) {
                hash = index;
            } else if (index.getIndexType() == IndexType.BTREE) {
                btree = index;
            }
        }
        return new IndexOptions(hash, btree);
    }

    private double estimateSeqCost(TableDefinition table) {
        int pages = Math.max(table.getPagesCount(), 1);
        return pages;
    }

    private double estimateIndexCost(TableDefinition table, double selectivity) {
        int pages = Math.max(table.getPagesCount(), 1);
        double logN = Math.log(pages) / Math.log(2);
        return logN + (pages * selectivity);
    }

    private double estimateSelectivity(AExpr.Op op) {
        if (op == AExpr.Op.EQ) {
            return SELECTIVITY_EQUALITY;
        }
        if (op == AExpr.Op.GT || op == AExpr.Op.GE || op == AExpr.Op.LT || op == AExpr.Op.LE) {
            return SELECTIVITY_RANGE;
        }
        return 1.0;
    }

    private IndexSelection pickBest(IndexSelection hashChoice, IndexSelection btreeChoice) {
        if (hashChoice == null) {
            return btreeChoice;
        }
        if (btreeChoice == null) {
            return hashChoice;
        }
        if (hashChoice.indexCost < btreeChoice.indexCost) {
            return hashChoice;
        }
        if (btreeChoice.indexCost < hashChoice.indexCost) {
            return btreeChoice;
        }
        return hashChoice;
    }

    private record IndexOptions(IndexDefinition hash, IndexDefinition btree) {
    }

    private record IndexSelection(String indexName,
                                  IndexType indexType,
                                  double indexCost,
                                  double seqCost,
                                  double selectivity) {
    }
}
