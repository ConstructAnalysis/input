# Input Service

Микросервис приёма маркетинговых данных для проекта Analysis. Он сохраняет данные пользователей в PostgreSQL и отправляет задания для обучения, анализа и прогнозирования в RabbitMQ. Для запросов пользователя используется JWT, который должен быть подписан тем же секретом, что и токены модуля Auth.

## Стек

- Java 17
- Spring Boot 3.4.3: Web, Data JPA, AMQP, Security
- PostgreSQL
- Liquibase
- RabbitMQ
- JWT (JJWT 0.11.5)
- Gradle
- Springdoc OpenAPI / Swagger UI

## Запуск локально через Gradle

Для запуска необходимы Java 17, PostgreSQL и RabbitMQ. По умолчанию приложение ожидает PostgreSQL на `localhost:5432` и RabbitMQ на `rabbitmq:5672`.

Создайте базу `input_analysis_db` в PostgreSQL и настройте адрес брокера через переменные окружения, если RabbitMQ доступен не по адресу `rabbitmq`. Например, при локальном RabbitMQ на `localhost:5672` установите `RABBITMQ_HOST=localhost`.

Из каталога `input` запустите приложение:

```bash
./gradlew bootRun
```

В Windows используйте:

```bat
gradlew.bat bootRun
```

Liquibase применит миграции при старте приложения. Сервис будет доступен на `http://localhost:8080`.

## Переменные окружения

Если переменная не задана, используется значение по умолчанию из `application.properties`.

| Переменная | Значение по умолчанию | Назначение |
| --- | --- | --- |
| `DB_URL` | `jdbc:postgresql://localhost:5432/input_analysis_db` | JDBC URL PostgreSQL |
| `DB_USERNAME` | `postgres` | Пользователь PostgreSQL |
| `DB_PASSWORD` | `root` | Пароль PostgreSQL |
| `RABBITMQ_HOST` | `rabbitmq` | Хост RabbitMQ |
| `RABBITMQ_PORT` | `5672` | Порт RabbitMQ |
| `RABBITMQ_USERNAME` | `guest` | Пользователь RabbitMQ |
| `RABBITMQ_PASSWORD` | `guest` | Пароль RabbitMQ |
| `RABBITMQ_RATING_EXCHANGE` | `marketing.exchange` | Exchange для отправки заданий |
| `RABBITMQ_ROUTING-KEY_TRAIN` | `train.key` | Routing key для задания обучения |
| `RABBITMQ_ROUTING-KEY_PREDICT` | `predict.key` | Routing key для задания прогнозирования |
| `RABBITMQ_ROUTING-KEY_ANALYSIS` | `analysis.key` | Routing key для задания анализа |
| `JWT_SECRET` | `myDefaultSecretKeyForLocalTests1234567890` | Секрет проверки JWT |

Пример настройки для локального запуска в Linux или macOS:

```bash
export DB_URL=jdbc:postgresql://localhost:5432/input_analysis_db
export DB_USERNAME=postgres
export DB_PASSWORD=root

export RABBITMQ_HOST=localhost
export RABBITMQ_PORT=5672
export RABBITMQ_USERNAME=guest
export RABBITMQ_PASSWORD=guest

export JWT_SECRET='replace-with-the-same-secret-used-by-auth'

./gradlew bootRun
```

Значение `JWT_SECRET` должно совпадать с секретом, которым Auth подписывает JWT. В production задайте собственный секрет и надёжные пароли для базы и брокера; не используйте локальные значения по умолчанию.

> В текущем `application.properties` имена переменных routing key содержат дефис: `RABBITMQ_ROUTING-KEY_TRAIN`, `RABBITMQ_ROUTING-KEY_PREDICT` и `RABBITMQ_ROUTING-KEY_ANALYSIS`. Некоторые платформы не позволяют задавать переменные окружения с дефисом. Если нужно переопределять routing keys через окружение, замените дефисы в именах placeholders и переменных на подчёркивания.

## API

Базовый путь: `/api/marketing`. Для запросов, связанных с данными пользователя, передавайте JWT в заголовке:

```http
Authorization: Bearer <jwt>
```

### Получить список платформ

`GET /api/marketing/platforms`

Пример ответа:

```json
[
  {
    "id": 1,
    "platformName": "VK"
  }
]
```

В начальные данные Liquibase входят платформы `VK`, `TV`, `NEWSPAPER` и `PROMOTIONAL`. Для получения актуальных идентификаторов используйте этот endpoint.

### Добавить маркетинговые данные

`POST /api/marketing/data`

Тело запроса — массив записей:

```json
[
  {
    "platformId": 1,
    "reportingMonth": "2025-01-01",
    "costs": 1500.00,
    "salesVolume": 4200.00
  }
]
```

Сервис сохраняет записи и отправляет задание на обучение в RabbitMQ. В ответ возвращается статус `201 Created`.

### Получить сохранённые данные

`GET /api/marketing/all/data`

Возвращает маркетинговые записи текущего пользователя.

### Удалить запись

`DELETE /api/marketing/all/data/{id}`

Удаляет запись с указанным идентификатором, если она принадлежит текущему пользователю. При успешном удалении возвращается `204 No Content`.

### Запустить анализ

`POST /api/marketing/analyze`

Отправляет задание на анализ данных пользователя в RabbitMQ.

Пример ответа:

```json
{
  "requestId": "8e39f4d0-41f0-45d7-bb2c-8e37e1933d22"
}
```

Возвращается статус `202 Accepted`.

### Запустить прогнозирование

`POST /api/marketing/predict`

Тело запроса:

```json
{
  "platformId": 1,
  "costs": 1500.00
}
```

Отправляет задание на прогнозирование в RabbitMQ. В ответе возвращается `requestId`, по которому downstream-сервисы могут связывать результат с запросом. Возвращается статус `202 Accepted`.

## RabbitMQ

Для заданий сервис использует exchange и routing keys из конфигурации:

- `marketing.exchange` — exchange по умолчанию;
- `train.key` — обучение;
- `predict.key` — прогнозирование;
- `analysis.key` — анализ.

Exchange и соответствующие bindings должны быть настроены в RabbitMQ и согласованы с сервисами, которые обрабатывают задания. В Docker-окружении контейнер должен иметь сетевой доступ к брокеру.

## Документация API

Swagger UI доступен по адресу:

`http://localhost:8080/swagger-ui/index.html`

OpenAPI-документ:

`http://localhost:8080/v3/api-docs`

## Запуск тестов

Из каталога `input` запустите все тесты модуля:

```bash
./gradlew test
```

Чтобы сначала очистить результаты предыдущей сборки:

```bash
./gradlew clean test
```

В Windows используйте:

```bat
gradlew.bat test
```

Текущий тест `@SpringBootTest` поднимает контекст приложения, поэтому PostgreSQL должен быть запущен и доступен с параметрами, заданными в `application.properties` или переменными окружения.

## Docker

В модуле есть `Dockerfile` для сборки образа приложения. Сам Dockerfile не запускает PostgreSQL или RabbitMQ: перед запуском контейнера настройте адреса доступных базы данных и брокера через переменные окружения.

Из каталога `input` соберите образ:

```bash
docker build -t input-service .
```

Запустите контейнер, передав адреса зависимостей, доступные из контейнера:

```bash
docker run --rm \
  -p 8080:8080 \
  -e DB_URL='jdbc:postgresql://<postgres-host>:5432/input_analysis_db' \
  -e DB_USERNAME='postgres' \
  -e DB_PASSWORD='<database-password>' \
  -e RABBITMQ_HOST='<rabbitmq-host>' \
  -e RABBITMQ_PORT='5672' \
  -e RABBITMQ_USERNAME='<rabbitmq-username>' \
  -e RABBITMQ_PASSWORD='<rabbitmq-password>' \
  -e JWT_SECRET='<same-secret-as-auth>' \
  input-service
```

Замените значения в угловых скобках на реальные адреса и секреты. `localhost` внутри контейнера указывает на сам контейнер, а не на компьютер, где он запущен.