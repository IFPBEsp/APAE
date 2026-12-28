# Armazenamento de Documentos (Bucket Compartilhado)

Este documento descreve como o backend da APAE Geral armazena documentos no MinIO/S3 após a adaptação para bucket compartilhado (issue [#1254](https://github.com/IFPBEsp/APAE/issues/1254)), bem como o levantamento das referências persistidas no PostgreSQL.

## Configuração

| Propriedade (`application.yaml`) | Variável de ambiente | Valor padrão | Descrição |
| :--- | :--- | :--- | :--- |
| `minio.bucket` | `MINIO_BUCKET` | `apae-geral` | Bucket compartilhado utilizado em todas as operações de documentos. |
| `minio.url` | `MINIO_URL` | — | Endpoint interno do MinIO usado pela API. |
| `minio.public.url` | `MINIO_PUBLIC_URL` | `http://localhost:9000` | Endpoint público usado na assinatura de URLs pré-assinadas (`GET`). |
| `minio.access.key` | `MINIO_ACCESS_KEY` | — | Chave de acesso da aplicação. |
| `minio.access.secret` | `MINIO_SECRET_KEY` | — | Segredo da aplicação. |

## Estrutura de Chaves e Operações

Nenhum bucket é criado dinamicamente pela aplicação. Todas as operações em `MinioDocumentApplicationService` atuam exclusivamente no bucket configurado (`minio.bucket`) usando o identificador do proprietário (`owner`, UUID do paciente ou do profissional) como prefixo da chave:

```text
<owner>/DOCUMENTO_<categoria>/<ano>/<tipo>/<id>
```

| Operação | Bucket | Chave / Prefixo no S3 |
| :--- | :--- | :--- |
| Upload (`putDocument`) | `minio.bucket` (`apae-geral`) | `<owner>/DOCUMENTO_<categoria>/<ano>/<tipo>/<id>` |
| Download (`getDocument`) | `minio.bucket` (`apae-geral`) | `<owner>/<name>` (normalizado sem duplicar `<owner>/`) |
| Exclusão (`removeDocument`) | `minio.bucket` (`apae-geral`) | `<owner>/<name>` (normalizado sem duplicar `<owner>/`) |
| URL pré-assinada (`getPresignedDocumentUrl`) | `minio.bucket` (`apae-geral`) | `<owner>/<name>` (normalizado sem duplicar `<owner>/`) |
| Listagem (`listDocuments`) | `minio.bucket` (`apae-geral`) | `<owner>/` ou `<owner>/DOCUMENTO_<categoria>[/<ano>[/<tipo>]]` |

### Verificação de Conexão na Inicialização

`MinioConfiguration.minioConnectionCheck` executa `bucketExists` (`HEAD /<bucket>`) apenas sobre o bucket configurado (`minio.bucket`), sem chamar `listBuckets()` (`s3:ListAllMyBuckets`).

Permissões mínimas necessárias para a credencial exclusiva da aplicação:

- No bucket (`arn:aws:s3:::apae-geral`): `s3:ListBucket` (e `s3:GetBucketLocation`, se aplicável).
- Nos objetos (`arn:aws:s3:::apae-geral/*`): `s3:GetObject`, `s3:PutObject`, `s3:DeleteObject`.

No ambiente local via Docker Compose, o serviço `minio-init` garante que o bucket `MINIO_BUCKET` (`apae-geral`) exista antes de iniciar `apae-geral-backend`.

## Auditoria de Referências no PostgreSQL (`apae_geral`)

Foram auditadas todas as migrations Flyway (`V1__create_schema.sql` até `V23__add_is_patient_to_patients.sql`), todas as entidades JPA e os fluxos de escrita/leitura no backend e frontend.

| Tabela / Coluna | Formato gravado atualmente | Guarda bucket ou URL? | Precisa de migração no banco? |
| :--- | :--- | :--- | :--- |
| `profissionais_da_saude.foto_perfil` (`VARCHAR(255)`) | UUID do documento (`document.id().toString()`), gravado em `HealthProfessionalApplicationServiceImpl.uploadProfessionalPhoto` | Não | **Não.** O UUID independe do nome do bucket ou do prefixo da chave. |
| `falta.documento_justificativa_id` (`VARCHAR(255)`, unique) | Nome relativo do documento (`DOCUMENTO_FALTA/<ano>/ANEXO_QUALQUER/<uuid>`), retornado por `DocumentDTO.name()` e enviado pelo frontend (`uploadJustificationDocument`) | Não | **Não.** `DocumentDTO.name()` mantém o formato relativo e `DocumentReferenceBuilder.buildObjectKey(owner, name)` adiciona o prefixo `<owner>/` automaticamente ao acessar o bucket `apae-geral`, mantendo total compatibilidade com registros antigos e novos. |
| Demais tabelas do schema `apae_geral` | Não armazenam referências a objetos do MinIO/S3 (documentos de pacientes e profissionais são descobertos via `listDocuments` usando `owner` e metadados `X-Amz-Meta-*`) | Não | **Não.** |

### Conclusão da Migração de Banco

Nenhuma coluna no PostgreSQL armazena nomes de buckets antigos, URLs completas do MinIO ou chaves incompatíveis com o novo mapeamento. Portanto, **não é necessária migração de dados no PostgreSQL** para a transição ao bucket compartilhado `apae-geral`.
