# Regras de negócio: agendamentos
 
Este documento descreve como o agendamento funciona hoje no código. Quando o comportamento atual tem um problema conhecido, isso está indicado junto da regra.
 
## Sumário
 
- [Arquivos](#arquivos)
- [Conceitos: regra e atendimento gerado](#conceitos-regra-e-atendimento-gerado)
- [Cadastro](#cadastro)
- [Recorrência](#recorrência)
- [Edição](#edição)
- [Horários disponíveis](#horários-disponíveis)
- [Ações no atendimento gerado](#ações-no-atendimento-gerado)
- [Exclusão da regra](#exclusão-da-regra)
- [Inativação do paciente](#inativação-do-paciente)
- [Decisões em aberto](#decisões-em-aberto)
 
## Arquivos
 
Caminhos a partir de `apps/api/src/main/java/br/org/apae/api/`:
 
| Arquivo | Conteúdo |
|---|---|
| `appointment/application/internal/AppointmentApplicationServiceImpl.java` | Cadastro, recorrência, edição, ações no atendimento gerado e inativação |
| `professional/application/internal/HealthProfessionalApplicationServiceImpl.java` | Horários disponíveis (`getAvailableTimes`) |
| `appointment/domain/model/Appointment.java` | Regra de agendamento (tabela `agendamentos`) |
| `appointment/domain/model/GeneratedAppointment.java` | Atendimento gerado (tabela `agendamento_gerado`) |
| `appointment/domain/repository/AppointmentRepository.java` | Consultas e inativação das regras |
| `appointment/domain/repository/GeneratedAppointmentRepository.java` | Consultas, conflitos e exclusão dos atendimentos gerados |
| `common/dto/appointment/request/appointment/CreateAppointmentDTO.java` | Validações de entrada do cadastro |
 
## Conceitos: regra e atendimento gerado
 
Um agendamento tem duas partes:
 
**Regra** (`Appointment`, tabela `agendamentos`): define o padrão de repetição.
 
| Campo | Coluna | Descrição |
|---|---|---|
| `professional` | `profissional_id` | Profissional que atende |
| `annualRegistration` | `cadastro_anual_id` | Registro anual do paciente. É por ele que a regra chega ao paciente |
| `frequencyDays` | `frequencia_dias` | Intervalo entre os atendimentos, em dias |
| `hour` | `hora` | Horário dos atendimentos |
| `initialDate` | `data_inicial` | Data do primeiro atendimento |
| `endDate` | `data_final` | Último dia de validade. Fica vazio enquanto a regra está ativa |
| `isActive` | `ativo` | Se a regra está em uso |
| `replacedBy` | `substituido_por_id` | Regra nova que substituiu esta, numa edição |
| `updatedFrom` | `atualizado_de_id` | Regra antiga da qual esta foi criada, numa edição |
 
**Atendimento gerado** (`GeneratedAppointment`, tabela `agendamento_gerado`): cada ocorrência concreta da regra.
 
| Campo | Coluna | Descrição |
|---|---|---|
| `appointment` | `agendamento_id` | Regra que gerou o atendimento |
| `scheduledDateTime` | `data_hora_agendada` | Data e hora calculadas pela recorrência |
| `overriddenDateTime` | `data_hora_sobrescrita` | Nova data e hora, quando o atendimento é remarcado |
| `performed` | `realizada` | Se o atendimento foi realizado |
| `cancelled` | `cancelada` | Se o atendimento foi cancelado |
| `cancellationReason` | `motivo_cancelamento` | Motivo do cancelamento (até 500 caracteres) |
| `patientId` | `paciente_id` | Copiado do registro anual da regra ao salvar (`syncPatientId`) |
 
A data efetiva de um atendimento é a data remarcada, se existir, ou a data calculada (`getEffectiveDateTime`). As consultas de atendimentos do dia e de conflito usam a data efetiva.
 
## Cadastro
 
Implementado em `AppointmentApplicationServiceImpl.create`, com validações de entrada em `CreateAppointmentDTO`.
 
As validações acontecem nesta ordem:
 
1. **Campos obrigatórios** (`CreateAppointmentDTO`): profissional, paciente, frequência, data inicial e horário. A frequência precisa ser maior que zero.
2. **Data e horário no passado:** a data inicial não pode ser anterior a hoje. Se for hoje, o horário não pode ter passado.
3. **Paciente:** quem está cadastrado só como aluno não pode ser agendado (`Patient.isPatient()`).
4. **Registro anual:** o paciente precisa ter registro anual no **ano corrente** (`Year.now(clock)`), e não no ano da data inicial. Sem ele, a API lança `AnnualRegistrationNotFound`.
5. **Profissional:** precisa existir.
6. **Disponibilidade do profissional** (`validateProfessionalAvailability`): a data inicial precisa cair de segunda a sexta, e o profissional precisa ter disponibilidade no dia e no turno. O turno é manhã se o horário for antes de 12h, e tarde a partir de 12h.
7. **Duplicidade** (`validateNoDuplicateAppointments`): para cada data da recorrência projetada, o paciente não pode ter outro atendimento não cancelado com o mesmo profissional no mesmo dia (`existsConflictForPatientAndProfessional`).
8. **Conflito de horário do profissional:** não pode haver outra regra ativa do mesmo profissional com a mesma data inicial e o mesmo horário (`existsByProfessionalIdAndInitialDateAndHourAndIsActiveTrue`). Se o banco recusar a gravação por violação de integridade, a API também responde com conflito (`AppointmentConflictException`).
 
Depois das validações, a regra é salva e os atendimentos de um ano são gerados (`generateAppointments`). O horário é gravado sem segundos.
 
Pontos de atenção no comportamento atual:
 
- O cadastro aceita **qualquer frequência positiva** (por exemplo, 10 dias). Só a edição restringe a 7, 14 ou 30.
- A disponibilidade é validada **só para a data inicial**. As datas seguintes da recorrência não são conferidas.
- A validação de turno não confere se o horário está dentro das faixas de 8h às 12h e de 13h às 17h, nem se é um horário de 30 em 30 minutos. Um horário como 6h ou 19h passa, desde que o profissional tenha disponibilidade no turno.
- O conflito de horário do profissional compara só regras com a **mesma data inicial**. Ocorrências de outras regras no mesmo dia e horário não são verificadas aqui.
 
## Recorrência
 
Implementada em `AppointmentApplicationServiceImpl.calculateRecurrence` e usada por `generateAppointments`.
 
- A partir da data inicial, a próxima data é calculada somando o intervalo à data base:
  - **7 dias:** semanal.
  - **14 dias:** quinzenal.
  - **30 dias:** mensal, no mesmo dia do mês seguinte (`plusMonths`). Os meses são somados sempre a partir da data inicial, então um agendamento no dia 31 cai no dia 28 (ou 29) de fevereiro e volta ao dia 31 em março.
  - **Qualquer outro valor:** soma esse número de dias.
- Os atendimentos são gerados de uma vez, no cadastro e na edição, **da data inicial até um ano depois** (`plusYears(1)`), incluindo essa data se ela cair na sequência.
- Não existe rotina que gere atendimentos além desse período. Veja as [decisões em aberto](#decisões-em-aberto).
- As datas geradas não são conferidas contra fim de semana nem contra a disponibilidade do profissional. Na recorrência mensal, uma data pode cair num sábado ou domingo.
- `generateAppointments` não cria um atendimento que já exista para a mesma regra e a mesma data e hora (`findByAppointmentIdAndScheduledDateTime`).
 
## Edição
 
Implementada em `AppointmentApplicationServiceImpl.update`.
 
A edição não altera a regra existente: ela encerra a regra antiga e cria uma nova.
 
1. Se a nova frequência for informada, precisa ser 7, 14 ou 30.
2. A regra precisa existir e estar ativa. Caso contrário, a API lança `AppointmentInactiveException`.
3. Campos não informados mantêm o valor da regra atual (data inicial, frequência e horário). O profissional e o registro anual não podem ser alterados.
4. Se a data mudou, a nova data não pode estar no passado. Se a data ou o horário mudou e a data é hoje, o horário não pode ter passado.
5. **Data de início da nova regra:** se a data inicial resultante for anterior a hoje (por exemplo, quando só o horário ou a frequência mudam num agendamento antigo), a nova regra começa no próximo atendimento da série a partir de hoje, mantendo o dia da semana e o intervalo (`findNextOccurrenceOnOrAfter`). Caso contrário, começa na data inicial informada.
6. A disponibilidade do profissional é validada para a data de início da nova regra. A duplicidade é validada como no cadastro, ignorando os atendimentos da própria regra editada.
7. A regra antiga recebe `active = false` e `endDate` igual ao dia anterior à data de início da nova regra. O `endDate` nunca fica antes da data inicial da regra antiga.
8. Os atendimentos gerados da regra antiga com data efetiva a partir da data de início da nova regra são apagados (`deleteFutureByAppointmentId`). Os atendimentos realizados, cancelados ou com falta são mantidos.
9. A nova regra é criada com o mesmo profissional e o mesmo registro anual, e as duas são ligadas: a antiga aponta para a nova em `replacedBy`, e a nova aponta para a antiga em `updatedFrom`.
10. Os atendimentos da nova regra são gerados por um ano a partir da data de início.
 
### Exemplo de edição
 
Regra original, cadastrada para atendimentos semanais às 14h a partir de segunda, 02/03/2026. Em 01/04/2026, ela é editada para quinzenal às 9h a partir de segunda, 06/04/2026.
 
**Antes:**
 
| Regra | Frequência | Horário | Data inicial | Data final | Ativa | replacedBy | updatedFrom |
|---|---|---|---|---|---|---|---|
| A | 7 | 14:00 | 02/03/2026 | vazio | sim | vazio | vazio |
 
Atendimentos de A: 02/03, 09/03, 16/03, 23/03, 30/03, 06/04, 13/04... até 01/03/2027, todos às 14h.
 
**Depois:**
 
| Regra | Frequência | Horário | Data inicial | Data final | Ativa | replacedBy | updatedFrom |
|---|---|---|---|---|---|---|---|
| A | 7 | 14:00 | 02/03/2026 | 05/04/2026 | não | B | vazio |
| B | 14 | 09:00 | 06/04/2026 | vazio | sim | vazio | A |
 
Atendimentos de A: 02/03, 09/03, 16/03, 23/03 e 30/03, às 14h. Os atendimentos a partir de 06/04 foram apagados.
 
Atendimentos de B: 06/04, 20/04, 04/05... até 05/04/2027, às 9h.
 
## Horários disponíveis
 
Implementado em `HealthProfessionalApplicationServiceImpl.getAvailableTimes`.
 
- Sábado e domingo retornam uma lista vazia.
- De segunda a sexta, os horários são gerados de 30 em 30 minutos, conforme as disponibilidades do profissional naquele dia:
  - **manhã:** de 8h a 11h30;
  - **tarde:** de 13h a 16h30.
- São excluídos os horários das regras ativas do profissional cuja **data inicial** é a data consultada (`HealthProfessionalRepository.findOccupiedHours`, que filtra por `a.initialDate = :date` e `a.isActive = true`).
- Se a data for hoje, são excluídos os horários que já passaram.
 
Ponto de atenção: este método usa o relógio do servidor (`LocalDate.now()` e `LocalTime.now()`), enquanto o serviço de agendamentos usa o `Clock` injetado. Se os dois estiverem em fusos diferentes, "hoje" pode não ser o mesmo dia para os dois.

Ponto de atenção: a consulta olha as regras, não os atendimentos gerados. Por isso, as ocorrências de regras que começaram em outra data não bloqueiam o horário: uma regra semanal iniciada em 02/03 às 14h não tira as 14h da lista em 09/03. Pelo mesmo motivo, remarcações (`overriddenDateTime`) não são consideradas, e um atendimento cancelado na data inicial da regra continua bloqueando o horário.
 
## Ações no atendimento gerado
 
Implementadas em `AppointmentApplicationServiceImpl.reschedule`, `markAsPerformed` e `cancel`.
 
| Ação | Método | O que faz | Validações atuais |
|---|---|---|---|
| Remarcar | `reschedule` | Grava a nova data e hora em `overriddenDateTime`. A data calculada original é mantida | Só confere se o atendimento existe |
| Marcar como realizado | `markAsPerformed` | Grava `performed = true` | Só confere se o atendimento existe |
| Cancelar | `cancel` | Grava `cancelled = true` e o motivo | Recusa se já estiver cancelado (`AppointmentAlreadyCancelledException`) |
 
`performed` e `cancelled` são campos independentes, não um único campo de status. A falta é registrada à parte, na tabela de faltas, ligada ao atendimento gerado (`Absence`).
 
### Diagrama de estados
 
O diagrama mostra o fluxo esperado:
 
```mermaid
stateDiagram-v2
    [*] --> Agendado: create ou update
    Agendado --> Remarcado: reschedule
    Remarcado --> Remarcado: reschedule
    Agendado --> Realizado: markAsPerformed
    Remarcado --> Realizado: markAsPerformed
    Agendado --> Cancelado: cancel com motivo
    Remarcado --> Cancelado: cancel com motivo
    Agendado --> ComFalta: registro de falta
    Remarcado --> ComFalta: registro de falta
    Agendado --> [*]: apagado por update ou inativação do paciente
    Remarcado --> [*]: apagado por update ou inativação do paciente
    Realizado --> [*]
    Cancelado --> [*]
    ComFalta --> [*]
```
 
Transições que o código **permite hoje**, mas que estão fora do fluxo esperado:
 
| De | Para | Por quê |
|---|---|---|
| Cancelado | Remarcado | `reschedule` não confere se o atendimento foi cancelado |
| Cancelado | Realizado | `markAsPerformed` não confere se o atendimento foi cancelado |
| Realizado | Cancelado | `cancel` só recusa atendimentos já cancelados |
| Qualquer um | Remarcado sem data ou para o passado | `reschedule` não valida a nova data |
 
A remarcação sem data, para o passado ou depois do cancelamento é tratada na issue "[FIX] Atendimento gerado aceita remarcação sem data, para o passado ou depois de cancelado".
 
## Exclusão da regra
 
Implementada em `AppointmentApplicationServiceImpl.delete`.
 
Apaga a regra e, em cascata, todos os seus atendimentos gerados (`cascade = CascadeType.ALL` e `orphanRemoval = true` em `Appointment.generatedAppointments`).
 
## Inativação do paciente
 
Implementada em `AppointmentApplicationServiceImpl.deactivateAndRemoveFutureAppointments`.
 
1. Todas as regras ativas do paciente recebem `active = false` e `endDate` igual a hoje (`AppointmentRepository.deactivateAllByPatientId`).
2. São apagados os atendimentos gerados do paciente com data efetiva a partir de agora, **exceto os que têm falta registrada** (`GeneratedAppointmentRepository.deleteFutureByPatientId`).
 
Os atendimentos passados são mantidos.
 
## Decisões em aberto
 
| # | Questão | Comportamento atual | Status |
|---|---|---|---|
| 1 | O que acontece depois de um ano de recorrência? | Os atendimentos param de existir sem aviso. Não há rotina que gere novos atendimentos nem aviso de que a agenda está acabando | Aguardando validação |
| 2 | O que acontece com um agendamento que atravessa a virada do ano? | A regra continua ligada ao registro anual do ano em que foi cadastrada, mesmo nas datas do ano seguinte. O cadastro exige registro anual do ano corrente, e não do ano da data inicial, então um agendamento feito em dezembro para janeiro usa o registro do ano anterior | Aguardando validação |
| 3 | A recorrência deve evitar fim de semana e dias sem disponibilidade do profissional? | Só a data inicial é validada. Na recorrência mensal, datas seguintes podem cair em fim de semana | Aguardando validação |
| 4 | O cadastro deve aceitar só 7, 14 e 30 dias, como a edição? | O cadastro aceita qualquer frequência positiva | Aguardando validação |
 