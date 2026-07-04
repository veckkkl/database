# Учебная мини-СУБД

Проект реализует упрощённую реляционную СУБД на Java: от разбора SQL до
физического выполнения запросов, хранения таблиц и работы с индексами.
Запросы можно выполнять локально через `SqlProcessor` или через TCP-сервер и
консольный клиент.

## Возможности

- полный SQL-пайплайн:
  Lexer → Parser → Semantic Analyzer → Planner → Optimizer → Executors;
- создание таблиц и вставка строк;
- `SELECT` с проекцией и фильтрацией;
- сравнения `=`, `!=`, `<`, `<=`, `>`, `>=`, а также `AND` и `OR`;
- Hash-индексы для поиска по равенству;
- B+Tree-индексы для поиска по равенству и диапазону;
- выбор индексного или последовательного сканирования оптимизатором;
- heap-хранилище таблиц, buffer pool и LRU replacement;
- сохранение каталога, таблиц и индексов между запусками;
- TCP-протокол, многопоточный сервер и интерактивный CLI;
- статистика выполнения: прочитанные строки и TID индексного сканирования.

## Требования

- JDK 17;
- Gradle Wrapper из репозитория.

Проверить окружение:

```bash
java -version
./gradlew --version
```

## Тесты

```bash
./gradlew test
```

HTML-отчёт создаётся в `build/reports/tests/test/index.html`.

## Запуск

### Локальный SQL-процессор

```bash
./gradlew --console=plain runSqlProcessor
```

### Сервер и клиент

В первом терминале:

```bash
./gradlew --console=plain runServer
```

Во втором терминале:

```bash
./gradlew --console=plain runClient
```

По умолчанию сервер слушает `127.0.0.1:54321`. Для выхода из клиента введите
`exit` или `quit`.

Данные создаются в локальном каталоге `data/`.

## Пример

```sql
CREATE TABLE users (id INT, name TEXT, age INT);

INSERT INTO users (id, name, age) VALUES (1, 'Ann', 21);
INSERT INTO users (id, name, age) VALUES (2, 'Bob', 18);
INSERT INTO users (id, name, age) VALUES (3, 'Cory', 27);

SELECT * FROM users;
SELECT name, age FROM users WHERE age >= 21;

CREATE INDEX idx_users_id ON users USING HASH (id);
CREATE INDEX idx_users_age ON users USING BTREE (age);

SELECT * FROM users WHERE id = 2;
SELECT name FROM users WHERE age > 20;
```

Если `USING` не указан, создаётся B+Tree-индекс.

## Архитектура

```text
SQL
 └─ Lexer
    └─ Parser
       └─ Semantic Analyzer
          └─ Logical Planner
             └─ Optimizer
                └─ Physical Executors
                   ├─ Seq Scan / Filter / Project
                   ├─ Hash Index Scan
                   ├─ B+Tree Index Scan
                   └─ Create Table / Insert / Create Index
                      └─ Catalog + Buffer Pool + Heap Storage
```

Основные пакеты:

- `lexer`, `parser`, `semantic` — разбор и проверка SQL;
- `planner`, `optimizer` — логический и физический планы;
- `execution` — Volcano-style executors и статистика;
- `catalog` — метаданные таблиц, столбцов и индексов;
- `memory`, `storage` — страницы, buffer pool и heap-файлы;
- `index` — Hash и B+Tree индексы;
- `server`, `net`, `cli` — сервер, протокол и консольный клиент.

## Поддерживаемый SQL

```text
CREATE TABLE table_name (column_name INT|TEXT, ...);
INSERT INTO table_name (column_name, ...) VALUES (literal, ...);
CREATE INDEX index_name ON table_name [USING HASH|BTREE] (column_name);
SELECT *|column_name [, ...]
FROM table_name
[WHERE expression];
```

Текущая версия не реализует `UPDATE`, `DELETE`, `DROP`, транзакции, агрегаты,
сортировку и полноценные `JOIN`.
