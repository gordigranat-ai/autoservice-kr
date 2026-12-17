# Автосервис — КР №1–№3

Учебный проект по одной предметной области: учёт клиентов, автомобилей, механиков и заказ-нарядов автосервиса. Все три контрольные используют общую модель данных, но разные технологии и уровни сложности.

| Модуль | Технологии | Что показывает |
|---|---|---|
| `autoservice-console` | Java 21, JDBC, PostgreSQL, Maven | КР №1 — консольное приложение со слоями UI → service → repository |
| `autoservice-javafx` | JavaFX, FXML, CSS, JDBC | КР №2 — настольный клиент с таблицами, фильтрами и статистикой |
| `autoservice-backend` | Spring Boot, REST, JPA, Security, JWT, Flyway, Docker | КР №3 — защищённый backend и web-интерфейс |

## Предметная область

- клиент;
- автомобиль;
- механик;
- заказ-наряд;
- статус заказа;
- приоритет;
- заметки и теги.

Основная сущность — **заказ-наряд**. Номер уникален, у автомобиля может быть несколько заказов, стоимость и срочность влияют на вычисляемый приоритет. Завершённые и отменённые заказы не участвуют в расчёте активного приоритета.

## Быстрый запуск

### КР №1 — консоль

```powershell
cd C:\java-pks
docker compose up -d
cd autoservice-console
mvn package
java -jar target/autoservice-console.jar
```

### КР №2 — JavaFX

```powershell
cd C:\java-pks\autoservice-javafx
mvn javafx:run
```

Требуется JDK 21 (например, SDK из IntelliJ IDEA). База — тот же PostgreSQL на порту `55433`.

### КР №3 — backend и web

```powershell
cd C:\java-pks\autoservice-backend
docker compose up -d --wait
```

- Web UI: http://localhost:8081/
- Swagger: http://localhost:8081/swagger-ui.html
- API: http://localhost:8081/api
- PostgreSQL: `jdbc:postgresql://localhost:55434/autoservice`
- логин: `admin@autoservice.local`
- временный пароль: `Adm1!Autoservice2026`

Подробности — в [autoservice-backend/README.md](autoservice-backend/README.md).

## Базы данных

| Модуль | Порт | База | Пользователь |
|---|---|---|---|
| КР №1 и №2 | 55433 | `autoservice` | `autoservice_app` |
| КР №3 | 55434 | `autoservice` | `autoservice_app` |

Это разные контейнеры и разные named volumes, чтобы контрольные не мешали друг другу.

## Тесты

```powershell
cd autoservice-console; mvn test
cd ..\autoservice-javafx; mvn test
cd ..\autoservice-backend; mvn test
```

## Документация

- [КР №1 — консоль](autoservice-console/README.md)
- [КР №2 — JavaFX](autoservice-javafx/README.md)
- [КР №3 — backend](autoservice-backend/README.md)
