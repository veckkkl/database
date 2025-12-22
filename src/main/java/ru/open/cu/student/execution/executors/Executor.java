package ru.open.cu.student.execution.executors;

/**
 * Базовый интерфейс исполнителя (executor)
 *
 * каждый executor реализует итераторный интерфейс:
 *  open - инициализация ресурсов
 *  next - получение следующей строки результата
 *  close - освобождение ресурсов
 */
public interface Executor {
    void open();
    Object next();
    void close();
}