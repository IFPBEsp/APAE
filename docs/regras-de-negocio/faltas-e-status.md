# Regras de faltas e do status ativo/inativo do paciente

> Documento de regras de negócio do backend (`apps/api`).
> Referência: issue #1217. Relacionada: #1070 (exibir e filtrar o status ativo/inativo dos pacientes).

## 1. Visão geral

O status ativo/inativo mostrado no **filtro da listagem de pacientes não é um campo gravado** no banco. Ele é **calculado a partir das faltas não justificadas** do paciente, no momento da consulta.

Existem **duas noções diferentes de "inativo"** no sistema (veja a [seção 7](#7-duas-noções-de-inativo)). Não confunda as duas.

## 2. Registro da falta

Uma falta fica **ligada a um atendimento gerado** (`GeneratedAppointment`). Ou seja, ela nasce de um atendimento que estava agendado e o paciente não compareceu.

Uma falta pode estar em dois estados:

| Estado | Entra na contagem do limite? |
|---|---|
| Não justificada | Sim |
| Justificada | Não |

## 3. Limite de faltas

| Item | Valor |
|---|---|
| Constante | `PatientSpecification.INACTIVE_ABSENCE_THRESHOLD` |
| Valor | `3` |
| Arquivo | `PatientSpecification.java` (linha 22) |

**Regra:** paciente com **3 ou mais faltas não justificadas** aparece como **inativo** no filtro de status. Com menos de 3, aparece como **ativo**.

### Como o filtro é aplicado

O filtro é o parâmetro `status` do endpoint `GET /patients` (valores `active` ou `inactive`), tratado em `PatientSpecification.filterBy`:

1. Conta as faltas com `isJustified = false`, agrupadas pelo paciente do atendimento gerado (`generatedAppointment.patientId`).
2. Seleciona os pacientes cuja contagem é maior ou igual a `INACTIVE_ABSENCE_THRESHOLD`.
3. `inactive` retorna esses pacientes. `active` retorna **todos os demais**, inclusive quem nunca teve falta.
4. Qualquer outro valor de `status` é **ignorado**: o filtro simplesmente não é aplicado.

O limite é uma constante fixa no código. Não é configurável por ambiente nem pela interface.

### Janela de tempo

**Não existe janela de tempo.** São contadas **todas as faltas não justificadas, de qualquer ano** (`PatientSpecification`, linhas 84 a 89).

> **Decisão pendente:** validar com a APAE se o limite deve considerar apenas o ano corrente. Enquanto isso não for decidido, vale o comportamento atual (todas as faltas, de qualquer ano). Veja a [seção 8](#8-decisão-sobre-a-janela-de-tempo).

## 4. Cálculo do status (exemplos)

Considere o limite de 3 faltas não justificadas.

| Situação do paciente | Faltas contadas | Status no filtro |
|---|---|---|
| 2 faltas, nenhuma justificada | 2 | **Ativo** |
| 3 faltas, nenhuma justificada | 3 | **Inativo** |
| 3 faltas, 1 justificada | 2 (a justificada sai da contagem) | **Ativo** |

Detalhe importante: justificar uma falta pode **devolver** o paciente para "ativo" no filtro, porque ela deixa de contar.

## 5. Endpoints de faltas

Os dois endpoints são declarados na interface `PatientController` e têm o **mesmo nome de parâmetro (`minAbsences`), mas padrões diferentes**.

| Endpoint | Linha | Padrão de `minAbsences` | Restrição |
|---|---|---|---|
| `GET /patients/absence-alert-ids` | 145 | `3` (usa o limite) | Precisa ser **maior ou igual a 1** |
| `GET /patients/with-absences` | 120 | `1` | Precisa ser **maior ou igual a 1** |

Os dois validam `minAbsences >= 1` (`@Min(1)`). O que muda é o valor padrão e o formato da resposta:

| | `absence-alert-ids` | `with-absences` |
|---|---|---|
| Retorno | Lista de ids (`List<UUID>`), **sem paginação** | Página de `PatientWithAbsencesResponseDTO` (paginado) |
| Filtro extra | Nenhum | `name` (texto de busca, opcional) |
| Padrão de `minAbsences` | `3`, o mesmo valor de `INACTIVE_ABSENCE_THRESHOLD` | `1` |
| Conta só faltas não justificadas? | Sim (descrição do endpoint) | _a confirmar no service_ |

### Por que os padrões são diferentes?

- **`absence-alert-ids`** alimenta o **alerta de faltas**. O padrão acompanha a constante `INACTIVE_ABSENCE_THRESHOLD`, então, sem parâmetro, o alerta aponta os mesmos pacientes que o filtro `inactive`.
- **`with-absences`** lista pacientes que têm **ao menos uma falta**, por isso o padrão é 1.

Se o front-end chamar os dois endpoints sem informar `minAbsences`, os resultados **não serão equivalentes**. Isso é esperado.

> O `minAbsences` do alerta pode ser alterado pelo chamador. Nesse caso o alerta deixa de coincidir com o filtro `inactive`.

## 6. Justificativa de falta

| Item | Detalhe |
|---|---|
| Método | `AbsenceApplicationServiceImpl.justify` (linha 73) |
| O que grava | O texto da justificativa e, opcionalmente, um documento (`justificationDocumentId`) |
| Efeito | A falta **sai da contagem** do limite |
| Desfazer | **Não há como desfazer** a justificativa |
| Justificar de novo | **Sobrescreve** a justificativa anterior |

## 7. Duas noções de "inativo"

| | Paciente **inativado** (manual) | Paciente **inativo por faltas** (filtro) |
|---|---|---|
| Como acontece | Alguém inativa o paciente manualmente | Calculado a partir das faltas não justificadas |
| Fica gravado? | Sim | Não, é calculado na hora |
| Efeito nos atendimentos futuros | **Remove** os atendimentos futuros (`GeneratedAppointmentRepository.deleteFutureByPatientId`) | **Nenhum**: não apaga nada |
| Reversível? | Depende da reativação manual | Muda sozinho conforme as faltas mudam (ex.: ao justificar) |

Resumo: a inativação manual **mexe na agenda**; o "inativo por faltas" **só muda o que aparece no filtro**.

## 8. Decisão sobre a janela de tempo

| Item | Registro |
|---|---|
| Pergunta | O limite de 3 faltas deve considerar apenas o ano corrente, ou todas as faltas de qualquer ano? |
| Comportamento atual | Todas as faltas não justificadas, de qualquer ano |
| Validado com a APAE? | **Pendente** |
| Decisão | _a preencher_ |
| Data | _a preencher_ |
| Responsável na APAE | _a preencher_ |

## 9. Como conferir no código

```bash
grep -rn "INACTIVE_ABSENCE_THRESHOLD" apps/api/src/main
grep -n "with-absences\|absence-alert-ids" apps/api/src/main/java/br/org/apae/api/patient/interfaces/controllers/PatientController.java
```

> As linhas citadas neste documento podem mudar com novas alterações no código. Em caso de dúvida, use os comandos acima.
