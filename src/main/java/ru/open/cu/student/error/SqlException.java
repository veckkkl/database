package ru.open.cu.student.error;

public class SqlException extends RuntimeException {
    public enum Stage {
        LEXER,
        PARSER,
        SEMANTIC,
        PLANNER,
        OPTIMIZER,
        EXECUTOR,
        STORAGE
    }

    private final Stage stage;
    private final String details;

    public SqlException(Stage stage, String message) {
        this(stage, message, null, null);
    }

    public SqlException(Stage stage, String message, String details) {
        this(stage, message, details, null);
    }

    public SqlException(Stage stage, String message, Throwable cause) {
        this(stage, message, null, cause);
    }

    public SqlException(Stage stage, String message, String details, Throwable cause) {
        super(message, cause);
        if (stage == null) {
            throw new IllegalArgumentException("stage is null");
        }
        this.stage = stage;
        this.details = details;
    }

    public Stage getStage() {
        return stage;
    }

    public String getDetails() {
        return details;
    }
}
