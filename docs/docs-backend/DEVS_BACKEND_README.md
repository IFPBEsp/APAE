# Guia do Desenvolvedor Back-End (Maven & Spring Boot)

Este guia apresenta a arquitetura, os módulos, a configuração, as migrations, o tratamento de erros, a validação de arquivos e os comandos de build/testes do back-end da APAE, desenvolvido com **Spring Boot**, **Java 21** e **Apache Maven**.

---

## Ferramenta de Build: Apache Maven

A API utiliza o **Apache Maven** para compilação, gerenciamento de dependências, geração de cobertura (JaCoCo) e execução de testes.

O projeto inclui o **Maven Wrapper (`mvnw` e `mvnw.cmd`)** em `apps/api/`, dispensando a instalação manual do Maven no sistema operacional.

---

## Estrutura de Diretórios e Arquitetura do Back-End

O back-end fica no monorepo em `apps/api/`:

```bash
apps/api/
├── .mvn/                                  # Configurações e binários do Maven Wrapper
├── src/
│   ├── main/
│   │   ├── java/br/org/apae/api/
│   │   │   ├── ApiApplication.java        # Classe principal (@SpringBootApplication)
│   │   │   ├── address/                   # Entidade e mapeamento de endereços
│   │   │   ├── appointment/               # Agendamentos recorrentes, atendimentos gerados e faltas
│   │   │   ├── auth/                      # Autenticação, segurança JWT, usuários e recuperação de senha
│   │   │   ├── common/                    # DTOs, validações customizadas, utilitários e handler/erros globais
│   │   │   ├── controllers/               # Implementações concretas (*ControllerImpl) dos contratos HTTP
│   │   │   ├── dashboard/                 # Métricas e visão geral do painel
│   │   │   ├── documents/                 # Armazenamento no MinIO, URLs pré-assinadas e validadores de arquivo
│   │   │   ├── notification/              # Envio de notificações por e-mail (SMTP)
│   │   │   ├── patient/                   # Pacientes, responsáveis, parentes, vacinas, transtornos e registros anuais
│   │   │   ├── professional/              # Profissionais de saúde, disponibilidades, foto e horários disponíveis
│   │   │   ├── servicearea/               # Áreas/tipos de atendimento (ServiceArea)
│   │   │   └── swagger/                   # Configuração do OpenAPI / Swagger (OpenApiConfig)
│   │   └── resources/
│   │       ├── application.yaml           # Configuração principal da aplicação
│   │       ├── application-dev.yaml       # Perfil de desenvolvimento (log SQL formatado)
│   │       └── db/migration/              # Migrations versionadas do Flyway (PostgreSQL)
│   └── test/
│       └── java/br/org/apae/api/          # Testes unitários e de controller (JUnit 5, Mockito, MockMvc)
├── mvnw                                   # Maven Wrapper para Linux/macOS
├── mvnw.cmd                               # Maven Wrapper para Windows
└── pom.xml                                # Dependências e plugins Maven
```

### Padrão Interface + Implementação nos Controllers

Os controllers da API seguem a separação entre **contrato HTTP/Swagger** e **implementação**:

- **`<modulo>/interfaces/controllers/*Controller.java`**: interfaces que declaram `@RequestMapping`, verbos HTTP (`@GetMapping`, `@PostMapping`, `@PutMapping`, `@PatchMapping`, `@DeleteMapping`), validações (`@Valid`) e anotações OpenAPI/Swagger (`@Tag`, `@Operation`, `@ApiResponse`).
- **`controllers/<modulo>/*ControllerImpl.java`**: classes anotadas com `@RestController` que implementam o contrato e delegam a execução para o serviço de aplicação (`*ApplicationService`), mantendo o código da implementação limpo e livre de anotações extensas de documentação.

### Camadas Internas dos Módulos

Os módulos de domínio organizam suas responsabilidades nas seguintes camadas:

| Camada | Responsabilidade | Exemplos |
| :--- | :--- | :--- |
| `interfaces/` | Contratos de entrada/saída, interfaces de controller, DTOs internos e validadores | `patient/interfaces/controllers/`, `documents/interfaces/validations/` |
| `application/` | Casos de uso e orquestração de regras de negócio (`interfaces/`, `internal/*ApplicationServiceImpl`), mappers e handlers de exceção do módulo | `appointment/application/internal/AppointmentApplicationServiceImpl.java` |
| `domain/` | Núcleo do domínio: entidades JPA (`model/`), repositórios (`repository/`), exceções de domínio (`exceptions/`) e enums | `patient/domain/model/Patient.java`, `appointment/domain/exceptions/` |
| `infrastructure/` | Integrações externas e configurações técnicas (segurança JWT, cliente MinIO, SMTP) | `auth/infrastructure/security/`, `documents/infrastructure/MinioConfiguration.java`, `notification/infrastructure/email/` |

---

## Caminho Base da API e Swagger (OpenAPI)

As configurações de servidor em `apps/api/src/main/resources/application.yaml` definem:

- `server.port`: `${API_PORT:8090}`
- `server.servlet.context-path`: `/apae-geral`
- `spring.mvc.servlet.path`: `/api`

Com isso, o **caminho base da API** local é:

- **Base URL:** `http://localhost:8090/apae-geral/api`
- **Swagger UI:** `http://localhost:8090/apae-geral/api/swagger-ui/index.html` (ou `http://localhost:8090/apae-geral/api/swagger-ui.html`)
- **Especificação OpenAPI (JSON):** `http://localhost:8090/apae-geral/api/v3/api-docs`

As rotas do Swagger e `/v3/api-docs/**` são liberadas em `SecurityFilter.PUBLIC_PATHS`. Para testar endpoints autenticados pelo Swagger UI, faça login em `POST /auth/signin`, copie o token JWT retornado e clique em **Authorize** (`bearerAuth`, configurado em `swagger/OpenApiConfig.java`).

---

## Variáveis de Ambiente e Perfil `dev`

O `application.yaml` importa opcionalmente `./.env` e `../../.env` (`spring.config.import`), permitindo executar a API localmente (IDE ou `pnpm dev:backend`) a partir do `.env` na raiz do repositório. Em containers/produção, as variáveis de ambiente do sistema operacional têm precedência.

### Perfil `dev` (`application-dev.yaml`)

Definir `SPRING_PROFILES_ACTIVE=dev` ativa `apps/api/src/main/resources/application-dev.yaml`, que habilita:

- `spring.jpa.properties.hibernate.format_sql: true`
- `logging.level.org.hibernate.SQL: DEBUG`

Sem `SPRING_PROFILES_ACTIVE=dev`, a aplicação roda no perfil padrão sem imprimir as queries SQL formatadas no console.

### Variáveis lidas pelo `application.yaml`

| Variável | Padrão | Obrigatória? | O que acontece se não for informada |
| :--- | :--- | :--- | :--- |
| `DB_URL` | — | **Sim** | Falha na inicialização do Spring (`PlaceholderResolutionException`) antes de conectar ao PostgreSQL. |
| `DB_USERNAME` | — | **Sim** | Falha na inicialização do Spring (`PlaceholderResolutionException`). |
| `DB_PASSWORD` | — | **Sim** | Falha na inicialização do Spring (`PlaceholderResolutionException`). |
| `JWT_SECRET` | — | **Sim** | Falha na inicialização do Spring ao criar o bean `JwtProvider` (`PlaceholderResolutionException`). |
| `JWT_EXPIRATION_HOURS` | `24` | Não | Tokens JWT passam a expirar em 24 horas. |
| `APP_FRONTEND_RESET_PASSWORD_URL` | `http://localhost:3000/apae-geral/auth/reset-password` | Não | Links enviados na recuperação de senha apontam para `localhost:3000`. |
| `MINIO_URL` | — | **Sim** | Falha na inicialização do Spring (`PlaceholderResolutionException`); se o endereço estiver inacessível, `minioConnectionCheck` aborta o startup com `IllegalStateException`. |
| `MINIO_ACCESS_KEY` | — | **Sim** | Falha na inicialização do Spring (`PlaceholderResolutionException`); se inválida, `minioConnectionCheck` aborta o startup. |
| `MINIO_SECRET_KEY` | — | **Sim** | Falha na inicialização do Spring (`PlaceholderResolutionException`); se inválida, `minioConnectionCheck` aborta o startup. |
| `MINIO_PUBLIC_URL` | `http://localhost:9000` | Não | URLs pré-assinadas de download/foto usam `http://localhost:9000`. |
| `MINIO_BUCKET` | `apae-geral` | Não | Usa o bucket `apae-geral` (falha no startup com `IllegalStateException` se esse bucket não existir no MinIO). |
| `MAIL_HOST` | `""` (vazio) | Não | A API sobe normalmente, mas `SmtpEmailSender` ignora o envio de e-mails e registra `"SMTP não configurado. Envio de e-mail ignorado."`. |
| `MAIL_PORT` | `0` | Não | Mesmo comportamento acima: SMTP considerado não configurado e envio ignorado. |
| `MAIL_USERNAME` | `""` (vazio) | Não | Mesmo comportamento acima: SMTP considerado não configurado e envio ignorado. |
| `MAIL_PASSWORD` | `""` (vazio) | Não | Mesmo comportamento acima: SMTP considerado não configurado e envio ignorado. |
| `MAIL_HEALTH_ENABLED` | `false` | Não | Mantém o health check de SMTP desabilitado no `/actuator/health`. |
| `CORS_ALLOWED_ORIGINS` | `http://localhost:3000` | Não | Apenas `http://localhost:3000` é permitido nas requisições CORS. |
| `API_PORT` | `8090` | Não | A API escuta na porta `8090`. |
| `PROFILE_PHOTO_BACKFILL_ENABLED` | `true` | Não | O backfill de metadados de fotos de perfil executa normalmente na inicialização. |
| `SPRING_PROFILES_ACTIVE` | — | Não | Sobe no perfil padrão, sem o log de SQL formatado de `application-dev.yaml`. |

---

## Como Executar

### 1. Pré-requisitos

- **Java JDK 21** instalado (`java -version`).
- **Docker** e **Docker Compose** para inicializar PostgreSQL e MinIO.
- Arquivo `.env` configurado na raiz do repositório (a partir de `.env.example`).

### 2. Subir Serviços de Infraestrutura (PostgreSQL + MinIO)

Na raiz do monorepo, execute:

```bash
pnpm dev:infra
# ou diretamente via Docker:
docker compose up -d db minio
```

### 3. Rodar a API

#### Opção A: A partir da raiz do monorepo (via pnpm)

```bash
pnpm dev:backend
```

#### Opção B: A partir da pasta `apps/api` (via Maven Wrapper)

```bash
cd apps/api

# Linux/macOS:
./mvnw spring-boot:run

# Windows (CMD/PowerShell):
.\mvnw.cmd spring-boot:run
```

---

## Como Executar os Testes

O projeto utiliza **JUnit 5**, **Mockito** e **Spring MockMvc**, gerenciados pelo `maven-surefire-plugin`.

### Rodar todos os testes

#### Pela raiz do monorepo:

```bash
pnpm test:api
```

#### Pelo terminal dentro de `apps/api`:

```bash
# Executa todos os testes
./mvnw test

# Compila, roda os testes e empacota o .jar
./mvnw clean package
```

### Rodar uma classe de teste específica

```bash
./mvnw test -Dtest=AuthApplicationServiceImplTest
# Outros exemplos reais: AuthControllerTest, UserServiceTest
```

### Rodar apenas um método de teste específico

```bash
./mvnw test -Dtest=UserServiceTest#createUserShouldSaveAuthenticatedApaeGeralUser
```

> **Dica no Windows PowerShell:** coloque o argumento `-Dtest=...` entre aspas para evitar que o PowerShell divida o parâmetro:
> ```powershell
> .\mvnw test "-Dtest=AuthApplicationServiceImplTest"
> .\mvnw test "-Dtest=UserServiceTest#createUserShouldSaveAuthenticatedApaeGeralUser"
> ```

---

## Comandos Maven Mais Utilizados

| Comando | Descrição |
| :--- | :--- |
| `./mvnw clean` | Limpa o diretório `target/` gerado em builds anteriores |
| `./mvnw compile` | Compila o código-fonte da aplicação |
| `./mvnw test` | Executa a suíte de testes automatizados |
| `./mvnw package` | Compila, roda testes, gera relatório JaCoCo e empacota o `.jar` executável |
| `./mvnw package -DskipTests` | Gera o `.jar` sem rodar a suíte de testes |
| `./mvnw spring-boot:run` | Inicializa a aplicação Spring Boot localmente |
| `./mvnw dependency:tree` | Exibe a árvore completa de dependências do projeto |

---

## Migrations do Banco de Dados (Flyway)

O schema `apae_geral` é gerenciado exclusivamente via **Flyway** (`spring.jpa.hibernate.ddl-auto: none`), com os scripts SQL versionados em `apps/api/src/main/resources/db/migration/`.

### Como criar uma nova migration

1. **Atualize sua branch com a `dev`** (`git fetch origin`) e confira qual é a última migration numerada em `apps/api/src/main/resources/db/migration/` (atualmente a última é `V25__move_vaccines_and_allergies_to_annual_registry.sql`, portanto a próxima deve ser `V26__...` — sempre verifique a `dev` antes de escolher o número para evitar colisões).
2. Crie o novo arquivo usando **dois underscores (`__`)** entre a versão e a descrição em `snake_case`:
   ```text
   apps/api/src/main/resources/db/migration/V<proximo_numero>__<descricao_em_snake_case>.sql
   ```
   Exemplo: `V26__add_observacoes_to_agendamentos.sql`.
3. **Nunca edite uma migration já aplicada ou mergeada na `dev`**: o Flyway compara o checksum de cada arquivo com a tabela `flyway_schema_history`. Alterar um arquivo antigo quebra a inicialização dos ambientes que já executaram aquela versão. Para corrigir ou ajustar algo, crie sempre uma nova migration com o número seguinte.
4. Valide a aplicação da migration localmente (`pnpm db:migrate` ou subindo a API) e atualize o diagrama ER caso haja alterações estruturais no banco.

---

## Tratamento de Exceções e Formato das Respostas de Erro

O tratamento de erros usa `@ControllerAdvice` organizado por precedência:

1. **Handlers específicos de módulo** (`@Order(Ordered.HIGHEST_PRECEDENCE)`): traduzem exceções de domínio em status HTTP semânticos (`400`, `401`, `404`, `409`, etc.):
   - `appointment/exceptions/AppointmentExceptionHandler.java`
   - `auth/exceptions/AuthExceptionHandler.java`
   - `patient/application/exceptions/PatientExceptionHandler.java`
   - `professional/application/exceptions/HealthProfessionalExceptionHandler.java`
   - `servicearea/application/exceptions/ServiceAreaExceptionHandler.java`
2. **Handler global de fallback** (`@Order(Ordered.LOWEST_PRECEDENCE)`):
   - `common/exceptions/handler/GlobalExceptionHandler.java` — trata erros de validação Bean Validation (`MethodArgumentNotValidException`, `HandlerMethodValidationException`, `ConstraintViolationException`), limite de upload (`MaxUploadSizeExceededException`), `ResponseStatusException`, erros HTTP padrão e, como último recurso, `Exception.class` (retorna `500` com um `correlationId` e grava a stack trace no log).

### Formato `ErrorResponse` (`common/exceptions/types/ErrorResponse.java`)

```json
{
  "timestamp": "2026-12-08T14:30:00.123456",
  "status": 404,
  "error": "Not Found",
  "message": "Agendamento não encontrado.",
  "path": "/apae-geral/api/appointments/..."
}
```

Para erros de validação de campos (`400 Bad Request`), o `GlobalExceptionHandler` retorna `ValidationErrorResponse` (`common/exceptions/types/ValidationErrorResponse.java`), que estende `ErrorResponse` adicionando a lista `fields`:

```json
{
  "timestamp": "2026-12-08T14:30:00.123456",
  "status": 400,
  "error": "Bad Request",
  "message": "Erro de validação",
  "path": "/apae-geral/api/professionals",
  "fields": [
    {
      "field": "email",
      "message": "O e-mail informado é inválido."
    }
  ]
}
```

---

## Validação de Arquivos e Limites de Upload

Os limites globais de upload multipart são configurados em `apps/api/src/main/resources/application.yaml` (`spring.servlet.multipart`):

- **Limite por arquivo (`max-file-size`):** `10MB`
- **Limite total por requisição (`max-request-size`):** `50MB`

Para validar arquivos nos DTOs e parâmetros de controller, utilize as anotações em `apps/api/src/main/java/br/org/apae/api/documents/interfaces/validations/` (todas suportam tanto `MultipartFile` único quanto `List<MultipartFile>`):

| Anotação | Regra validada |
| :--- | :--- |
| `@ValidFileFormat` | Permite apenas **PDF, JPG, JPEG, PNG, DOCX e WEBP** (valida content-type e extensão do nome do arquivo). |
| `@ValidImageFormat` | Permite apenas imagens **PNG, JPG, JPEG e WEBP** (usado para fotos de perfil). |
| `@ValidFileSize` | Valida o tamanho máximo por arquivo (padrão `10 MB`, ajustável via `maxSize`). |
| `@NotEmptyFiles` | Garante que o arquivo ou a lista enviada não esteja nula nem vazia. |

---

## Atualização do Diagrama ER

O modelo entidade-relacionamento do schema `apae_geral` é mantido em dois arquivos versionados no repositório:

- `docs/docs-database/ER-squema.puml`: definição fonte em PlantUML;
- `docs/docs-database/ER-squema.svg`: imagem SVG gerada a partir do `.puml` e referenciada no `README.md`.

### Quando atualizar

Atualize o diagrama sempre que uma nova migration em `apps/api/src/main/resources/db/migration/` criar, remover ou alterar tabelas, colunas, tipos SQL, nulabilidade (`NOT NULL` / nullable), chaves (`PK`, `FK`, `UK`) ou relacionamentos no schema `apae_geral`.

### Como atualizar

1. Edite `docs/docs-database/ER-squema.puml` para refletir o estado consolidado do schema `apae_geral`:
   - Declare cada entidade a partir da coluna 0 (`entity "nome_tabela" as nome_tabela {`) usando os nomes reais de tabelas e colunas em `snake_case`;
   - Marque colunas obrigatórias (`NOT NULL`) com `*` e colunas opcionais (nullable) com `<<opcional>>`;
   - Atualize o comentário de cabeçalho e o `title` do diagrama com o nome da última migration considerada.
2. Regere `docs/docs-database/ER-squema.svg` executando o PlantUML via Docker (pré-requisito já utilizado no projeto):
   ```bash
   MSYS_NO_PATHCONV=1 docker run --rm -v "$(pwd)/docs/docs-database:/data" plantuml/plantuml -tsvg /data/ER-squema.puml
   ```
   No Git Bash (Windows), a variável `MSYS_NO_PATHCONV=1` impede que os caminhos `/data` sejam convertidos para caminhos do Windows; em Linux/macOS ela é ignorada.

   Caso possua a CLI local do PlantUML instalada, você também pode gerar o SVG diretamente com:
   ```bash
   plantuml -tsvg docs/docs-database/ER-squema.puml
   ```
3. Valide se a quantidade de entidades declaradas no `.puml` corresponde às tabelas criadas pelas migrations e garanta que `ER-squema.puml` e `ER-squema.svg` sejam enviados juntos no mesmo Pull Request.

---

## Documentação Oficial e Referências

- **Documentação Apache Maven:** https://maven.apache.org/guides/
- **Spring Boot Maven Plugin:** https://docs.spring.io/spring-boot/docs/current/maven-plugin/reference/htmlsingle/
- **JUnit 5 User Guide:** https://junit.org/junit5/docs/current/user-guide/
- **Flyway Documentation:** https://documentation.red-gate.com/fd
