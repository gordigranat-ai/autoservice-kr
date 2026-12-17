# КР №3 — backend «Автосервис»

Spring Boot REST API для учёта заказ-нарядов автосервиса. Продолжает КР №1 и КР №2: та же предметная область, основная сущность — заказ-наряд, справочник — автомобиль. JavaFX-клиент из КР №2 остаётся отдельным настольным приложением, а этот backend предоставляет REST API для web-интерфейса и будущего Android-клиента из КР №4.

## Стек

- Java 21, Spring Boot 3.5.5
- Spring Web, Spring Security, Spring Data JPA, Bean Validation
- PostgreSQL 17, Flyway
- JWT (access + refresh-сессия), BCrypt
- Swagger / OpenAPI
- Apache Commons CSV
- Docker Compose
- JUnit 5, Spring Boot Test, H2 для тестов

## Быстрый запуск

Нужен Docker Desktop.

```powershell
cd C:\java-pks\autoservice-backend
docker compose up -d --wait
```

Или готовый скрипт:

```powershell
powershell -ExecutionPolicy Bypass -File .\start-compose.ps1
```

Остановка без удаления данных:

```powershell
docker compose down
```

Полное удаление базы (осторожно):

```powershell
docker compose down -v
```

### Адреса

| Назначение | Адрес |
|---|---|
| Web-интерфейс | http://localhost:8081/ |
| Swagger UI | http://localhost:8081/swagger-ui.html |
| REST API | http://localhost:8081/api |
| OpenAPI JSON | http://localhost:8081/v3/api-docs |
| Health | http://localhost:8081/actuator/health |
| PostgreSQL | jdbc:postgresql://localhost:55434/autoservice |

### Учётная запись администратора

Создаётся при первом запуске на пустой базе из `.env`:

- логин: `admin@autoservice.local`
- временный пароль: `Adm1!Autoservice2026`

После первого входа на чистой базе система потребует заменить временный пароль. В текущей демо-базе флаг смены снят, чтобы Postman-коллекция работала сразу; после `docker compose down -v` обязательная смена включится снова. Пароль и JWT-секрет хранятся только в `.env`, в репозиторий реальные секреты не коммитятся (для сдачи есть `.env.example`).

## Docker

`docker-compose.yml` поднимает два сервиса:

- `db` — PostgreSQL 17, healthcheck `pg_isready`, named volume `autoservice_postgres`;
- `backend` — Spring Boot в контейнере Maven/Temurin 21, ждёт healthcheck базы, публикуется только на `127.0.0.1:8081`.

Порт PostgreSQL публикуется на `127.0.0.1:55434`. Обычный `docker compose down` не удаляет volume с данными.

## Архитектура

```text
ru.mirea.autoservice
├── AutoServiceApplication
├── config/       Spring Security, OpenAPI, AppProperties, bootstrap-администратор
├── controller/   REST-контроллеры
├── service/      бизнес-логика и транзакции
├── repository/   Spring Data JPA
├── domain/       JPA-сущности и enum
├── dto/          входные и выходные модели
├── security/     JWT, роли, текущий пользователь, BCrypt
├── filter/       безопасный разбор поиска и JPA Specification
├── error/        единый JSON-формат ошибок
├── web/          correlation ID, пагинация, метаданные запроса
└── db/migration/ Flyway-миграции
```

SQL и JPQL не собираются из пользовательской строки. Умный фильтр разбирается в типобезопасную модель `OrderFilter`, а запрос строится через Criteria API.

## Основные сущности

| Сущность | Таблица | Назначение |
|---|---|---|
| `RepairOrder` | `repair_order` | Основная сущность — заказ-наряд |
| `Car` | `car` | Справочник автомобилей |
| `OrderNote` | `repair_order_note` | Заметки к заказ-нару |
| `UserAccount`, `Role` | `app_user`, `app_user_role` | Пользователи и роли |
| `RefreshSession` | `refresh_session` | Серверные refresh-сессии |
| `AuditEvent` | `audit_event` | Журнал аудита |

Заказ-наряд содержит UUID, номер, описание, клиента, телефон, автомобиль, механика, статус, стоимость, признак срочности, вычисляемый приоритет, теги, архив, даты и `version`.

Статусы: `NEW`, `IN_PROGRESS`, `DONE`, `CANCELLED`.

Приоритет (`NOT_APPLICABLE`, `LOW`, `MEDIUM`, `HIGH`, `CRITICAL`) рассчитывается на сервере по статусу, стоимости и срочности. Клиент не может передать его напрямую.

## REST API

| Назначение | Метод и адрес |
|---|---|
| Вход | `POST /api/auth/login` |
| Refresh | `POST /api/auth/refresh` |
| Выход | `POST /api/auth/logout` |
| Текущий пользователь | `GET /api/auth/me` |
| Список заказ-нарядов | `GET /api/orders?q=&page=&size=&sort=` |
| Карточка | `GET /api/orders/{id}` |
| Создание | `POST /api/orders` |
| Изменение | `PUT /api/orders/{id}` |
| Архив | `DELETE /api/orders/{id}` |
| Восстановление | `POST /api/orders/{id}/restore` |
| Окончательное удаление | `DELETE /api/orders/{id}/permanent` |
| Массовые операции | `POST /api/orders/bulk` |
| Проверка CSV | `POST /api/orders/import/preview` |
| Применение CSV | `POST /api/orders/import/apply` |
| Экспорт CSV | `GET /api/orders/export?q=` |
| Заметки | `GET /api/orders/{id}/notes` |
| Справочник автомобилей | `GET /api/references` |
| Аналитика | `GET /api/analytics/summary` |
| Пользователи | `GET /api/admin/users` |
| Аудит | `GET /api/admin/audit` |

Пример поиска:

```text
GET /api/orders?q=статус:в_работе срочно:да стоимость>20000 приоритет:высокий
```

Поддерживаются фильтры по автомобилю, статусу, срочности, приоритету, тегу, архиву и стоимости с операторами `<`, `<=`, `=`, `>=`, `>`.

### Фильтры по сущностям

| Сущность | Параметры |
|---|---|
| Заказы | `q`, `status`, `priority`, `urgent`, `archived`, `carId`, `client`, `mechanic`, `minCost`, `maxCost`, `tag`, `createdFrom`, `createdTo` |
| Автомобили | `q`, `active`, `activeOnly`, `yearFrom`, `yearTo` |
| Заметки | `q`, `pinned`, `authorId` |
| Пользователи | `q`, `role`, `enabled` |
| Аудит | `q`, `eventType`, `entityType`, `actor`, `from`, `to` |

`q` без wildcard — подстрока, `*` — любая последовательность, `?` — один символ. Регистр не важен; `%` и `_` экранируются.

## Postman

Готовая Postman-коллекция: [коллекция](postman/AutoService-KR3.postman_collection.json) и [окружение](postman/AutoService-KR3.postman_environment.json).

Коллекция содержит 32 запроса по заказам, автомобилям, заметкам, пользователям, аудиту и аналитике. Фильтры поддерживают обычную подстроку и маски `*` / `?`.

## Роли

| Роль | Права |
|---|---|
| `VIEWER` | просмотр заказ-нарядов, справочника и аналитики |
| `EDITOR` | создание, изменение, архивирование, заметки, CSV, массовые операции |
| `ADMIN` | всё выше + справочник, пользователи, аудит, окончательное удаление, Swagger |

Роли проверяются на сервере через `@PreAuthorize`, а не только скрываются в интерфейсе.

## Безопасность

- BCrypt, стоимость 12;
- короткоживущий access JWT;
- refresh-токен хранится в БД в виде SHA-256 хеша, при обновлении ротируется;
- повторное использование старого refresh-токена отзывает активные сессии пользователя;
- блокировка после серии неудачных попыток входа;
- обязательная смена временного пароля;
- единый JSON-формат ошибок без stack trace;
- correlation ID для HTTP-запросов;
- CSP, запрет frame, `Referrer-Policy`, ограничение прав контейнеров.

## Flyway и база

Схема создаётся миграцией `src/main/resources/db/migration/V1__initial_schema.sql`.

Hibernate работает с `ddl-auto: validate`, то есть схема должна совпадать с сущностями. В миграции создаются таблицы пользователей, ролей, refresh-сессий, автомобилей, заказ-нарядов, тегов, заметок и аудита, индексы и ограничения целостности.

Начальные данные: 5 автомобилей и 10 заказ-нарядов с разными статусами и приоритетами.

## Тесты

```powershell
mvn test
```

Проверяются:

- загрузка Spring-контекста;
- расчёт приоритета;
- разбор умного фильтра;
- политика паролей.

Для тестов используется H2 в режиме PostgreSQL, Flyway отключён, схема создаётся Hibernate.
