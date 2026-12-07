# Cadastro de paciente
 
Este documento reúne as regras do cadastro de paciente: as etapas, o rascunho, os campos obrigatórios e opcionais, o registro anual, os documentos e os uploads (de paciente e de profissional). A sessão e a expiração do login estão em [Autenticação](autenticacao.md).
 
Issues relacionadas: [#1115](https://github.com/IFPBEsp/APAE/issues/1115), [#1132](https://github.com/IFPBEsp/APAE/issues/1132), [#1134](https://github.com/IFPBEsp/APAE/issues/1134), [#1149](https://github.com/IFPBEsp/APAE/issues/1149) e [#1150](https://github.com/IFPBEsp/APAE/issues/1150) a [#1159](https://github.com/IFPBEsp/APAE/issues/1159).
 
## Índice
 
- [Etapas](#etapas)
- [Rascunho](#rascunho)
- [Campos obrigatórios e opcionais](#campos-obrigatórios-e-opcionais)
- [Registro anual](#registro-anual)
- [Documentos do paciente](#documentos-do-paciente)
- [Uploads (paciente e profissional)](#uploads-paciente-e-profissional)
 
## Etapas
 
O cadastro fica em `apps/apae/src/app/patients/create/`, com uma página por etapa. O estado das seis etapas fica num único reducer ([`register-context/reducer.ts`](../../apps/apae/src/domains/patients/hooks/register-context/reducer.ts)), exposto pelo [`MembersRegisterProvider`](../../apps/apae/src/domains/patients/hooks/use-members-register-context.tsx). O `PageOrchestrator` troca a URL conforme a etapa atual do estado.
 
```mermaid
flowchart LR
    P["1. Dados Pessoais<br/>/personal"] --> K["2. Parentesco<br/>/kinships"]
    K --> R["3. Responsável<br/>/responsible"]
    R --> A["4. Endereço<br/>/address"]
    A --> S["5. Saúde e Social<br/>/additional"]
    S --> F["6. Perfil e Documentos<br/>/profile"]
    F -->|Salvar| API["POST /patients<br/>multipart"]
    API -->|201| L["Lista de pacientes"]
    API -->|409 CPF ou RG já cadastrado| P
    API -->|400| E["Etapa do campo com erro"]
    F -->|Laudo ausente| S
```
 
| Etapa (enum) | Página | O que grava no estado |
|---|---|---|
| `personal` | `/patients/create/personal` | Dados pessoais e cópias de CPF, RG e certidão de nascimento |
| `kinships` | `/patients/create/kinships` | Lista de parentes. O parente marcado como responsável legal preenche nome e parentesco do responsável. |
| `guardian` | `/patients/create/responsible` | Responsável e endereço dele. "Mora com o paciente" faz o endereço do paciente vir preenchido com o do responsável, se ainda estiver vazio. |
| `address` | `/patients/create/address` | Endereço do paciente e comprovante de residência |
| `additionals` | `/patients/create/additional` | Transtornos, laudo, tipos de atendimento, BPC, renda, doenças, medicação, vacinas e alergias |
| `profile` | `/patients/create/profile` | Paciente e/ou Aluno, foto. O botão final envia o cadastro. |
 
Regras da navegação:
 
- Os dados de uma etapa vão para o estado quando o usuário clica em **Próximo** e a validação passa. O **Voltar** de "Responsável" e de "Endereço" também grava o que foi digitado, sem validar. Nas outras etapas, o "Voltar" descarta o que foi digitado.
- Ao salvar, o front confere se o laudo está anexado. Se não estiver, volta para "Saúde e Social" com o aviso `Anexe novamente o laudo`.
- Respostas do `POST /patients`: `201` leva à lista de pacientes; `409` volta para "Dados Pessoais" e marca o campo em conflito (CPF ou RG); `400` vai para a etapa do primeiro campo com erro.
 
### Edição
 
A edição (`/patients/{id}/edit/{etapa}`) reaproveita as mesmas páginas, com estas diferenças:
 
- Ao abrir a tela, os dados vêm de `GET /patients/{id}` e os documentos pessoais já enviados, da listagem `personals`.
- Nas etapas "Dados Pessoais" e "Endereço", a cópia do CPF, a do RG, a da certidão de nascimento e o comprovante de residência podem ser anexados ou substituídos. Eles são enviados ao salvar em "Perfil", um por vez, depois do `PUT /patients/{id}`: o documento que já existe é substituído (`PATCH /patients/{id}/documents/{documentId}`) e o que ainda não existe é enviado (`POST /patients/{id}/documents`, categoria `PERSONAL`). Se um envio falhar, a tela mostra o erro e para, mas os dados do paciente já foram salvos.
- A foto é trocada na etapa "Perfil" e enviada ao salvar (`PUT /patients/{id}/photo`).
- A etapa "Saúde e Social" mostra apenas o aviso de que essas informações são gerenciadas por ano no Registro Anual, na página de detalhes do paciente.
- O envio é `PUT /patients/{id}` (JSON). Desmarcar "Paciente" de quem tem agendamentos ativos responde `400` `Cancele os agendamentos antes de desmarcar Paciente`.
 
## Rascunho
 
Arquivo: [`draft-storage.ts`](../../apps/apae/src/domains/patients/utils/draft-storage.ts).
 
| Item | Regra |
|---|---|
| Onde | `localStorage` do navegador |
| Chave | `apae_register_cache` no cadastro, `apae_edit_cache_<id do paciente>` na edição |
| Conteúdo | `{ ownerId, data }`. `data` é o estado inteiro do reducer (as seis etapas e a etapa atual), **sem os arquivos** |
| Dono (`ownerId`) | O valor de `apae_session_id`, que o login grava com o e-mail do usuário |
| Quando grava | 1 segundo depois de cada mudança no estado (a cada **Próximo** e no **Voltar** de "Responsável" e "Endereço") |
| Quando restaura | Ao abrir o cadastro, se o `ownerId` for o do usuário logado. Rascunhos de outro usuário são apagados. |
| Quando apaga | Depois de um `POST` ou `PUT` com sucesso, no logout ("Sair") e no login de outro usuário |
 
Os arquivos ficam de fora porque objetos `File` não podem ser gravados no `localStorage`. Os seis arquivos descartados são: cópia do CPF, cópia do RG, cópia da certidão de nascimento, comprovante de residência, laudo e foto.
 
### O que se perde ao recarregar a página
 
**No cadastro:**
 
- O que foi digitado na etapa atual e ainda não foi gravado no estado (ver "Regras da navegação").
- Todos os arquivos anexados. O aviso `Os arquivos anexados não ficam salvos no rascunho...` só aparece quando a página é recarregada na etapa "Perfil e Documentos". Nas outras etapas, os arquivos somem sem aviso.
- O laudo é obrigatório, então o salvamento é barrado até ele ser anexado de novo. Os outros cinco arquivos são opcionais: se não forem anexados de novo, o paciente é cadastrado sem eles.
 
O que já estava gravado no estado é restaurado, e o usuário volta para a etapa em que estava.
 
**Na edição:** tudo o que não foi salvo, inclusive os arquivos escolhidos. O rascunho `apae_edit_cache_<id>` é gravado, mas ao recarregar a tela busca o paciente na API e esses dados substituem o rascunho.
 
### O que se perde quando a sessão expira
 
Quando a API responde 401, o front leva ao login com `?sessionExpired=true` e **mantém** os rascunhos (detalhes em [Autenticação](autenticacao.md#expiração-no-meio-de-um-formulário)).
 
- Se o mesmo usuário entrar de novo, o rascunho do cadastro é restaurado, com as mesmas perdas de uma recarga: os arquivos e o que ainda não tinha sido gravado no estado.
- Se outro usuário entrar, os rascunhos do anterior são apagados.
- O envio que recebeu o 401 não é repetido: o usuário precisa salvar de novo.
- Na edição, vale a mesma regra da recarga: os dados voltam da API e as mudanças não salvas se perdem.
 
## Campos obrigatórios e opcionais
 
"Front" é o esquema Zod da etapa ([`member-schemas.ts`](../../apps/apae/src/domains/patients/schemas/member-schemas.ts)). "Back" são as anotações de validação dos DTOs `CreatePatientDTO` e `UpdatePatientDTO` (`apps/api/.../common/dto/patient/request/`). A coluna "Migration" indica quando a coluna do banco deixou de ser `NOT NULL`.
 
### Dados pessoais
 
| Campo | JSON | Front | Back | Migration |
|---|---|---|---|---|
| Nome completo | `fullName` | Obrigatório (nome e sobrenome, até 100 caracteres) | Obrigatório | |
| CPF | `cpf` | Obrigatório (formato e dígitos verificadores) | Obrigatório e válido. Único entre pacientes. | |
| Cópia do CPF | arquivo `cpf` | Opcional | Opcional | |
| CNS | `cns` | Obrigatório (`000 0000 0000 0000`) | Obrigatório | |
| NIS | `nis` | Opcional (11 dígitos, se preenchido) | Opcional | V14 |
| RG | `rg` | Opcional | Opcional. Único entre pacientes. | V13 |
| Órgão emissor | `issuingAgency` | Obrigatório se o RG for preenchido | Opcional | V13 |
| Data de emissão do RG | `issueDate` | Obrigatória se o RG for preenchido. Posterior ao nascimento e no máximo 50 anos atrás. | Opcional | V13 |
| Cópia do RG | arquivo `rg` | Opcional | Opcional | |
| Número da certidão de nascimento | `birthCertificateNumber` | Obrigatório (1 a 32 dígitos) | Obrigatório | |
| Cartório, livro e folha | `registryOffice`, `book`, `fls` | Obrigatórios quando a certidão tem de 1 a 31 dígitos (modelo antigo, sem matrícula). Com 32 dígitos, os campos ficam ocultos. | Opcionais | V15 |
| Cópia da certidão de nascimento | arquivo `birth_certificate` | Opcional | Opcional | |
| Data de nascimento | `birthDate` | Obrigatória, não futura, no máximo 150 anos atrás | Obrigatória e no passado | |
| Naturalidade | `nationality` | Obrigatória | Obrigatória | |
| Telefone | `contact` | Opcional (formato `(00) 00000-0000`, se preenchido) | Opcional | V16 |
 
### Parentes
 
| Campo | JSON | Front | Back | Migration |
|---|---|---|---|---|
| Lista de parentes | `parents` | Pelo menos um | Pelo menos um | |
| Nome | `parents[].name` | Obrigatório (nome e sobrenome) | Obrigatório | |
| Parentesco | `parents[].kinship` | Obrigatório | Obrigatório | |
| Vivo | `parents[].isAlive` | Sempre enviado (caixa de seleção) | Obrigatório | |
| CPF | `parents[].cpf` | Opcional (válido, se preenchido) | Opcional (válido, se preenchido) | V22 |
| RG | `parents[].rg` | Opcional | Opcional | V13 |
| Profissão | `parents[].profession` | Opcional (2 caracteres ou mais, se preenchida) | Opcional | V20 |
| Responsável legal | (não é enviado) | Opcional. Preenche nome e parentesco do responsável. | | |
 
### Responsável
 
| Campo | JSON | Front | Back | Migration |
|---|---|---|---|---|
| Nome | `guardian.name` | Obrigatório (nome e sobrenome) | Obrigatório | |
| Parentesco | `guardian.kinship` | Obrigatório | Obrigatório | |
| Contato | `guardian.contact` | Opcional (formato de telefone, se preenchido) | Opcional | V18 |
| Endereço | `guardian.address` | Obrigatório (regras da tabela abaixo) | Obrigatório (regras da tabela abaixo) | |
| Mora com o paciente | (não é enviado) | Opcional | | |
 
### Endereço (do paciente e do responsável)
 
| Campo | JSON | Front | Back |
|---|---|---|---|
| CEP | `cep` | Obrigatório (`99999-999`) | Obrigatório (`99999-999`) |
| Estado | `state` | Obrigatório (UF da lista) | Obrigatório (2 letras maiúsculas) |
| Cidade | `city` | Obrigatória (2 a 60 caracteres) | Obrigatória (2 a 60 caracteres) |
| Bairro | `neighborhood` | Obrigatório (2 a 60 caracteres) | Obrigatório (2 a 60 caracteres) |
| Rua | `street` | Obrigatória (2 a 80 caracteres) | Obrigatória (2 a 80 caracteres) |
| Número | `number` | Obrigatório. "Sem número?" envia `SN`. | Obrigatório (até 10 letras, números, `/` ou `-`) |
| Complemento | `complement` | Opcional (até 60 caracteres) | Opcional (até 60 caracteres) |
| Comprovante de residência | arquivo `proof_of_address` | Opcional (só do paciente) | Opcional |
 
### Saúde e Social
 
No cadastro, todos os campos desta etapa, menos o laudo, formam o primeiro registro anual (`annualRegistry`).
 
| Campo | JSON | Front | Back | Migration |
|---|---|---|---|---|
| Transtornos / deficiência | `annualRegistry.disorders` | Obrigatório (pelo menos um) | Não exige quantidade mínima. Cada nome precisa existir no cadastro de transtornos. | |
| Laudo | arquivo `reports` | **Obrigatório** | **Obrigatório** (pelo menos um arquivo não vazio) | |
| Tipos de atendimento | `annualRegistry.serviceArea` | Obrigatório (pelo menos um) | A lista é obrigatória, mas pode vir vazia. Cada área precisa existir. | |
| BPC | `annualRegistry.bpc` | Sempre enviado (sim ou não) | Obrigatório | |
| Renda familiar | `annualRegistry.familyIncome` | Opcional (no mínimo R$ 200,00, se preenchida) | Opcional (positiva, se preenchida) | V21 |
| Doenças | `annualRegistry.diseases` | Opcional | Opcional | V17 |
| Medicação contínua | `annualRegistry.continuousMedication` | Opcional | Opcional | |
| Vacinas | `annualRegistry.vaccines` | Opcional | Opcional. Cada nome precisa existir no cadastro de vacinas. | V25 |
| Alergias | `annualRegistry.allergies` | Opcional | Opcional (até 255 caracteres) | V25 |
| Ano do registro | `annualRegistry.year` | Preenchido com o ano atual | Obrigatório | |
 
### Perfil
 
| Campo | JSON | Front | Back |
|---|---|---|---|
| Paciente / Aluno | `isPatient`, `isStudent` | Pelo menos uma das duas opções | `isStudent` obrigatório. `isPatient` opcional: no cadastro, ausente vale `true`. O back não exige que uma das duas seja verdadeira. |
| Foto | arquivo `photo` | Opcional (só imagem) | Opcional (só imagem) |
| Data de cadastro | `registrationDate` | Preenchida com a data atual | Obrigatória no cadastro |
 
## Registro anual
 
Os dados que mudam de um ano para outro ficam na tabela `cadastros_anuais`, com **um registro por paciente por ano** (restrição `uk_cadastros_anuais_paciente_ano`). Cada registro guarda: BPC, renda familiar, doenças, medicação contínua, transtornos, tipos de atendimento, alergias e vacinas. Alergias e vacinas passaram do paciente para o registro na migration V25, que copiou para cada registro existente as que estavam no paciente.
 
### Endpoints (`/patients/{id}/annual-registry`)
 
| Método e rota | O que faz | Respostas |
|---|---|---|
| `POST /` | Cria o registro de um ano | `201`. `409` se o ano já tem registro. `404` se o paciente não existe. |
| `GET /{year}` | Busca o registro do ano | `200` ou `404` |
| `GET /years` | Lista os anos com registro | `200` |
| `PUT /{registryId}` | Substitui o registro (o ano não muda) | `200` ou `404` |
| `PATCH /{registryId}` | Atualiza parte do registro | `200`. `409` se o novo ano já tem registro. |
| `DELETE /{registryId}` | Exclui o registro | `204` ou `404` |
 
O primeiro registro é criado junto com o paciente, no `POST /patients`, com o ano atual.
 
### O que é copiado para o ano seguinte
 
No detalhe do paciente, o botão de novo ano abre o modal do registro anual ([`use-annual-registry-modal.ts`](../../apps/apae/src/domains/patients/annual-registry/use-annual-registry-modal.ts)):
 
1. O front busca os anos com registro e carrega o **mais recente**.
2. O formulário vem preenchido com estes dados do registro mais recente: **BPC**, **renda familiar**, **doenças**, **medicação contínua**, **transtornos**, **tipos de atendimento**, **alergias** e **vacinas**.
3. Cada ano guarda as próprias alergias e vacinas: mudar esses campos no ano novo não altera os anos anteriores.
4. **Documentos não são copiados.** Laudos e exames ficam guardados por ano, e a lista do ano novo começa vazia.
5. O ano começa no ano atual e pode ser trocado (do próximo ano até 30 anos atrás).
6. Ao salvar, o front envia tudo, inclusive alergias e vacinas, no próprio `POST` do registro. O cadastro do paciente não é alterado. Na edição de um ano existente, o envio é o `PUT /{registryId}`.
 
Se o ano escolhido já tiver registro, a API responde `409` e o modal mostra `Este ano já possui um registro cadastrado.`
 
### Exigência para criar agendamento
 
Para criar um agendamento, o paciente precisa:
 
- estar marcado como **Paciente**: se for só Aluno, a API responde `400` com a orientação de editar o cadastro;
- ter **registro anual no ano corrente**, pelo relógio do servidor: o agendamento fica ligado a esse registro.
 
Sem o registro do ano corrente, a API lança `AnnualRegistrationNotFound` (`Cadastro não encontrado.`). Nenhum handler trata essa exceção, então a resposta é `500` com a mensagem genérica `Ocorreu um erro interno. Informe o código ... ao suporte.`
 
## Documentos do paciente
 
### Armazenamento
 
Os arquivos ficam no MinIO, no bucket `MINIO_BUCKET` (padrão `apae-geral`), com esta chave:
 
```
<id do paciente>/DOCUMENTO_<CATEGORIA>/<ANO>/<TIPO>/<uuid do documento>
```
 
| Categoria (API) | Valor na chave | Uso |
|---|---|---|
| `MEDICAL` | `MEDICO` | Laudos, exames e outros documentos médicos |
| `PERSONAL` | `PESSOAL` | RG, CPF, certidão, comprovante de residência e foto |
| `SCHOOL` | `ESCOLAR` | Documentos escolares |
| `ABSENCE` | `FALTA` | Anexos de justificativa de falta |
 
O ano é o do envio, a menos que a requisição informe outro.
 
No cadastro (`POST /patients`), cada arquivo vai para:
 
| Parte do multipart | Categoria | Tipo |
|---|---|---|
| `rg` | `PERSONAL` | `RG` |
| `cpf` | `PERSONAL` | `CPF` |
| `birth_certificate` | `PERSONAL` | `BIRTH_CERTIFICATE` |
| `proof_of_address` | `PERSONAL` | `PROOF_OF_ADDRESS` |
| `photo` | `PERSONAL` | `PHOTO` |
| `reports` (um ou mais) | `MEDICAL` | `MEDICAL_REPORT` |
 
### Endpoints (`/patients/{id}/documents`)
 
| Método e rota | O que faz | Respostas |
|---|---|---|
| `GET /medicals`, `GET /personals`, `GET /schools` | Lista os documentos da categoria, com URL de download. `?year=` filtra pelo ano. Sem ele, lista todos os anos. | `200` ou `404` |
| `POST /` | Envia um documento. Partes: `file`, `category` e `type` (nomes do enum, como `MEDICAL` e `EXAMINATION`) e `year` (opcional). | `201`. `400` para categoria ou tipo inválido. |
| `PATCH /{documentId}` | Substitui o arquivo, mantendo categoria, tipo e ano. Parte: `file`. | `200` com a nova URL. `404` se o documento não existe. `400` se o tipo não pode ser substituído. |
| `GET /download?documentName=` | Gera a URL de um documento pelo nome. Usado nos anexos de justificativa de falta. | `200` |
| `PUT /patients/{id}/photo` | Troca a foto. Parte: `photo`. Remove as fotos do ano corrente antes de gravar a nova. | `200` |
 
Só podem ser substituídos o laudo (`MEDICAL` / `MEDICAL_REPORT`) e os documentos pessoais RG, CPF, certidão de nascimento e comprovante de residência.
 
No modal do registro anual, o envio usa `category=MEDICAL` e o tipo escolhido entre `MEDICAL_REPORT` (Laudo), `EXAMINATION` (Exame) e `OTHER` (Outro), com o ano do registro.
 
### URLs de download
 
As listagens, a substituição e a foto devolvem **URLs pré-assinadas do MinIO, válidas por 1 hora**, montadas com o endereço público `MINIO_PUBLIC_URL` (padrão `http://localhost:9000`). Depois de 1 hora, é preciso listar de novo para obter uma URL nova.
 
## Uploads (paciente e profissional)
 
Esta seção substitui o antigo `docs/docs-tests/TESTS_UPLOAD_PROFISSIONAL.md` e vale para os dois cadastros.
 
### Validadores do backend
 
Ficam em [`documents/interfaces/validations`](../../apps/api/src/main/java/br/org/apae/api/documents/interfaces/validations).
 
| Validador | Regra |
|---|---|
| `@ValidFileFormat` | Documento: PDF, JPG/JPEG, PNG, WEBP ou DOCX |
| `@ValidImageFormat` | Imagem: JPG/JPEG, PNG ou WEBP |
| `@ValidFileSize` | Até 10 MB por arquivo |
| `@NotEmptyFiles` | Pelo menos um arquivo não vazio |
 
Os dois validadores de formato conferem o **tipo MIME** (quando o cliente envia) e a **extensão** do nome do arquivo (quando há nome). Os dois precisam estar na lista. Um arquivo vazio ou ausente passa nos validadores de formato e tamanho; quem barra a ausência é o `@NotEmptyFiles` ou o `@NotNull`.
 
### Limites de tamanho
 
| Limite | Valor | Origem |
|---|---|---|
| Por arquivo | 10 MB | `@ValidFileSize` e `spring.servlet.multipart.max-file-size` |
| Por requisição | 50 MB | `spring.servlet.multipart.max-request-size` |
 
Acima de qualquer um dos dois, o Spring recusa a requisição antes dos validadores e a API responde `400` com `O arquivo excede o limite máximo permitido de 10MB`. A mensagem é a mesma quando o estouro é do total de 50 MB.
 
O front repete as regras de formato e de 10 MB por arquivo em [`document.schema.ts`](../../apps/apae/src/schemas/shared/document.schema.ts) e [`photo.schema.ts`](../../apps/apae/src/lib/photo.schema.ts), mas confere só o tipo MIME (não a extensão) e não soma o tamanho total.
 
### Onde cada validador é usado
 
| Rota | Partes do multipart | Regra |
|---|---|---|
| `POST /patients` | `rg`, `cpf`, `birth_certificate`, `proof_of_address` | Documento, opcional |
| | `photo` | Imagem, opcional |
| | `reports` | Documento, obrigatório (um ou mais) |
| `POST /patients/{id}/documents` | `file` | Documento |
| `PATCH /patients/{id}/documents/{documentId}` | `file` | Documento |
| `PUT /patients/{id}/photo` | `photo` | Imagem |
| `POST /professionals` | `volunteerAgreement`, `curriculum` | Documento, obrigatório |
| | `attachmentAny` | Documento, opcional |
| | `profilePhoto` | Imagem, opcional |
| `PATCH /professionals/{id}/documents` | `volunteerAgreement`, `curriculum` | Documento, opcional. Se enviado, substitui o atual do mesmo tipo. |
| | `attachmentAny` (um ou mais) | Documento, opcional. Cada arquivo é **adicionado**. |
| `PATCH /professionals/{id}/photo` | `file` | Imagem, obrigatória |
 
Os documentos de profissional ficam na categoria `PROFISSIONAL`, com a mesma estrutura de chave dos de paciente. `GET /professionals/{id}/documents` lista os documentos com URL de 1 hora. `DELETE /professionals/{id}/documents/{documentId}` remove um documento (`204`, ou `404` se ele não existe).
 
Quando um validador falha, a API responde `400` `Erro de validação`, com a mensagem do validador no campo. Exemplo: `Extensão de arquivo 'txt' não permitida. Formatos permitidos: PDF, JPG, PNG, DOCX, WEBP`.
 
### Como testar pela linha de comando
 
Todas as rotas exigem token. Com a API local:
 
```bash
API=http://localhost:8090/apae-geral/api
TOKEN=$(curl -s -X POST "$API/auth/signin" -H "Content-Type: application/json" \
  -d '{"username":"admin@teste.local","password":"123456"}' | sed 's/.*"token":"\([^"]*\)".*/\1/')
 
# Exame válido para um paciente (201)
curl -X POST "$API/patients/<ID>/documents" -H "Authorization: Bearer $TOKEN" \
  -F "file=@exame.pdf" -F "category=MEDICAL" -F "type=EXAMINATION"
 
# Formato inválido (400)
curl -X POST "$API/patients/<ID>/documents" -H "Authorization: Bearer $TOKEN" \
  -F "file=@notas.txt" -F "category=MEDICAL" -F "type=OTHER"
 
# Arquivo acima de 10 MB (400)
dd if=/dev/zero of=grande.pdf bs=1M count=11
curl -X POST "$API/patients/<ID>/documents" -H "Authorization: Bearer $TOKEN" \
  -F "file=@grande.pdf" -F "category=MEDICAL" -F "type=OTHER"
 
# Foto de profissional que não é imagem (400)
curl -X PATCH "$API/professionals/<ID>/photo" -H "Authorization: Bearer $TOKEN" \
  -F "file=@curriculo.pdf"
```
 
As credenciais acima são as do seed de desenvolvimento (ver o README). Para conferir os arquivos gravados, abra o console do MinIO em `http://localhost:9001` (usuário e senha `MINIO_ROOT_USER` e `MINIO_ROOT_PASSWORD` do `.env`) e navegue no bucket `apae-geral` até a pasta com o id do paciente ou do profissional.
 