<div align="center">

# RELATÓRIO DE MELHORIAS — SISTEMA APAE (2026.2)

**Instituto Federal da Paraíba — Campus Esperança**

28/11/2026

</div>

---

# Sistema APAE — Squad Tríade

## Equipe

- Aline Mouzinho da Silva — Product Owner (PO)
- Dário Matias Sales — Scrum Master (SM)
- Camila Moura Maia Dornelas — Desenvolvedora
- João Francisco da Silva Monte — Desenvolvedor
- João Victor de Lucena Silva — Desenvolvedor
- José Arthur de Araújo Almeida — Desenvolvedor
- Mateus Miranda da Silva — Desenvolvedor (entrou a partir do dia 24/11/2026)
- Paulo Moura Menezes — Desenvolvedor
- Pedro Pereira da Silva — Desenvolvedor (entrou a partir do dia 17/11/2026)
- Ruan Gouveia dos Santos — Desenvolvedor (entrou a partir do dia 23/11/2026)
- Valdênio Pantaleão dos Santos — Desenvolvedor

## 1. Visão Geral

No semestre 2026.1, os produtos de Pacientes, Profissionais da Saúde e Agendamento do sistema da Associação de Pais e Amigos dos Excepcionais (APAE) concluíram seus Produtos Mínimos Viáveis (MVPs, do inglês _Minimum Viable Product_), com as principais funcionalidades implementadas e em funcionamento.

Em 2026.2, a Squad Tríade passou a atuar nos três produtos ao mesmo tempo. O objetivo foi aproximar o sistema da rotina real da instituição. Para isso, a squad apresentou o sistema à equipe da APAE e conversou com as voluntárias. Também comparou os formulários do sistema com as fichas em papel usadas no dia a dia. A partir desse retorno, foram feitos ajustes nas telas, principalmente no cadastro de pacientes, para que o sistema se adapte à realidade dos atendidos, e não o contrário.

Além disso, a equipe corrigiu problemas encontrados durante os testes e reforçou a segurança dos dados. A organização interna do sistema também foi melhorada, o que deixa a manutenção mais simples nos próximos semestres.

## 2. Principais Melhorias

Neste semestre, o sistema passou a:

- Permitir o cadastro de pacientes mesmo quando o responsável não tem em mãos todas as informações e documentos;
- Aceitar certidões de nascimento do modelo antigo e permitir anexar uma cópia da certidão;
- Salvar o cadastro em andamento, evitando a perda do que já foi preenchido;
- Reaproveitar informações do ano anterior ao fazer o registro anual do paciente;
- Filtrar pacientes ativos e inativos na listagem;
- Exibir a idade do paciente nos dados pessoais;
- Oferecer busca e paginação na tela de vacinas;
- Mostrar mensagens mais claras quando algo não pode ser salvo;
- Restringir o acesso de cada usuário às funções do seu perfil.

## 3. Melhorias por Tela

### 3.1 Listagem de Pacientes

A listagem de pacientes ganhou um filtro de pacientes ativos e inativos. Com ele, a equipe da APAE identifica com facilidade quem está sendo acompanhado no momento.

Também foram corrigidas situações em que pacientes já excluídos ainda apareciam nas pesquisas. Além disso, agora é possível excluir um paciente que tenha agendamentos vinculados, o que antes era bloqueado pelo sistema.

![Figura 1 — Listagem de pacientes, com o status ativo ou inativo de cada paciente e o filtro por status](imagens/listagem-pacientes/listagem-ativos-inativos.png)
*Figura 1 — Listagem de pacientes, com o status ativo ou inativo de cada paciente e o filtro por status*

### 3.2 Cadastro e Edição de Pacientes

O cadastro de pacientes foi a tela que mais recebeu ajustes. Durante as conversas com as voluntárias, ficou claro que nem todos os responsáveis levam todas as informações e documentos no momento do cadastro. Nas próprias fichas em papel da APAE, vários campos costumam ficar em branco. Por orientação da instituição, os seguintes campos passaram a ser **opcionais**:

- Telefone do paciente;
- Doenças. O campo também passou a deixar claro que vale para doenças atuais e anteriores;
- Alergias;
- Vacinas tomadas;
- Renda familiar;
- Profissão do parente;
- Contato de emergência do responsável.

A foto do paciente também deixou de ser obrigatória no cadastro.

Outra necessidade da instituição eram as **certidões de nascimento antigas**. Muitos atendidos têm certidões no modelo antigo, que não possuem a numeração atual e trazem os dados de cartório, livro e folha. Antes essas certidões eram recusadas pelo sistema. Agora o cadastro aceita esse modelo, com campos próprios para cartório, livro e folha, e permite **anexar uma cópia da certidão**.

Também foram feitas melhorias para facilitar o preenchimento:

- **Cadastro salvo durante o preenchimento:** se o usuário sair da tela no meio do processo, as informações já digitadas não se perdem;
- **Endereço do responsável:** pode ser reaproveitado como endereço do paciente, sem precisar digitar tudo de novo;
- **Dados reais aceitos:** o sistema deixou de recusar nomes, endereços e órgãos emissores reais que antes eram barrados por regras de validação rígidas demais;
- **Etapa de Saúde e Social:** voltou a aparecer corretamente na edição do paciente.

![Figura 2 — Dados pessoais: certidão de nascimento antiga com cartório, livro e folha, anexo da cópia da certidão e campos opcionais, como NIS e telefone](imagens/cadastro-paciente/1-dados-pessoais.png)
*Figura 2 — Dados pessoais: certidão de nascimento antiga com cartório, livro e folha, anexo da cópia da certidão e campos opcionais, como NIS e telefone*

![Figura 3 — Dados dos parentes: profissão opcional e opção de usar o endereço do responsável como endereço do paciente](imagens/cadastro-paciente/2-parentes.png)
*Figura 3 — Dados dos parentes: profissão opcional e opção de usar o endereço do responsável como endereço do paciente*

![Figura 4 — Saúde e Social: doenças (atuais e anteriores), alergias, vacinas e renda familiar como campos opcionais](imagens/cadastro-paciente/3-saude-social.png)
*Figura 4 — Saúde e Social: doenças (atuais e anteriores), alergias, vacinas e renda familiar como campos opcionais*

![Figura 5 — Perfil e documentos: foto do paciente opcional](imagens/cadastro-paciente/4-perfil-documentos.png)
*Figura 5 — Perfil e documentos: foto do paciente opcional*

### 3.3 Dados do Paciente e Registro Anual

Na tela de informações do paciente, o cartão de dados pessoais passou a exibir a **idade** do paciente, calculada automaticamente a partir da data de nascimento.

No **registro anual**, que confirma todo ano que o paciente continua sendo atendido pela APAE, as informações de saúde e as alergias registradas no ano anterior agora já vêm preenchidas. Assim, a equipe só precisa atualizar o que mudou. Também foi corrigida a exibição de pacientes cadastrados sem foto.

![Figura 6 — Informações do paciente, com a idade calculada automaticamente e os dados da certidão antiga](imagens/dados-paciente/idade.png)
*Figura 6 — Informações do paciente, com a idade calculada automaticamente e os dados da certidão antiga*

![Figura 7 — Edição do registro anual (Saúde e Social) com as informações do paciente já preenchidas](imagens/registro-anual/edicao-saude-social.png)
*Figura 7 — Edição do registro anual (Saúde e Social) com as informações do paciente já preenchidas*

### 3.4 Documentos

O envio de fotos e documentos passou a funcionar da mesma forma em todas as telas do sistema. Quando o arquivo é grande demais ou está em um formato não aceito, o usuário recebe uma mensagem clara explicando o problema.

Também foi corrigida a consulta aos documentos médicos dos pacientes, que em algumas situações não funcionava.

![Figura 8 — Envio de documento com o aviso de arquivo acima do limite de 10 MB](imagens/documentos/limite-tamanho-arquivo.png)
*Figura 8 — Envio de documento com o aviso de arquivo acima do limite de 10 MB*

### 3.5 Vacinas e Transtornos

A tela de **Vacinas** ganhou **busca por nome** e **paginação**, o que facilita encontrar uma vacina específica conforme a lista cresce.

Nas telas de Vacinas e de Transtornos, o cadastro e a edição passaram a usar o mesmo formulário. Assim, as duas ações funcionam da mesma forma para o usuário.

![Figura 9 — Tela de vacinas com busca por nome e paginação](imagens/vacinas/busca-paginacao.png)
*Figura 9 — Tela de vacinas com busca por nome e paginação*

### 3.6 Profissionais da Saúde

No cadastro de profissionais, o sistema passou a recusar números de Cadastro de Pessoa Física (CPF) inválidos já no preenchimento. Também foi corrigido um problema em que a edição de um profissional falhava sem motivo aparente.

Antes, o sistema exibia a mensagem "atualizado com sucesso" mesmo quando o envio da foto ou de documentos falhava. Agora o usuário só vê a confirmação quando tudo foi salvo de fato. O documento profissional passou a ser verificado no formulário, e cadastro e edição agora usam a mesma tela.

### 3.7 Agendamentos e Controle de Faltas

No controle de faltas, o aviso de pacientes que atingiram o limite de faltas sem justificativa passou a aparecer para **todos** os pacientes nessa situação. Antes, alguns casos não eram sinalizados.

Registrar uma falta deixou de recarregar a página inteira, o que torna o uso mais rápido. Na lista de pacientes com faltas, a busca por nome passou a encontrar o paciente independentemente de o nome ser digitado com letras maiúsculas ou minúsculas.

![Figura 10 — Agendamentos do dia, com a falta registrada e o aviso de limite de faltas ao lado do nome do paciente](imagens/agendamentos/agendamentos-do-dia.png)
*Figura 10 — Agendamentos do dia, com a falta registrada e o aviso de limite de faltas ao lado do nome do paciente*

![Figura 11 — Controle de faltas: a busca encontra o paciente mesmo com o nome digitado em letras minúsculas](imagens/agendamentos/controle-de-faltas.png)
*Figura 11 — Controle de faltas: a busca encontra o paciente mesmo com o nome digitado em letras minúsculas*

## 4. Segurança e Estabilidade

O Sistema APAE guarda informações pessoais e de saúde dos atendidos, por isso a squad deu atenção especial à proteção desses dados:

- Cada usuário passou a acessar apenas as funções correspondentes ao seu perfil;
- O tempo de sessão passou a ser respeitado corretamente, e o acesso é bloqueado quando a sessão expira;
- Ao sair do sistema, as informações de pacientes guardadas temporariamente no navegador são apagadas;
- As mensagens de erro ficaram mais claras para o usuário e deixaram de mostrar detalhes internos do sistema.

A equipe também reorganizou a estrutura interna do sistema e criou testes automáticos. Esses testes verificam se as funcionalidades continuam funcionando a cada nova alteração. Essas melhorias não aparecem diretamente nas telas, mas reduzem o surgimento de novos erros e facilitam a continuidade do projeto.

## 5. Visitas à APAE

### 5.1 Visita 1 — 09/11/2026

**Participantes:** Paulo Moura Menezes e Valdênio Pantaleão dos Santos

**Objetivo:** treinamento das voluntárias da APAE no uso do sistema.

A visita teve caráter de **treinamento**. A squad apresentou às voluntárias o fluxo de trabalho com os pacientes no sistema, passo a passo, mostrando principalmente:

- A **listagem de pacientes**, ponto de partida para pesquisar, consultar e acessar os cadastros;
- A **tela de cadastro de paciente**, com o preenchimento dos dados pessoais, dos responsáveis, dos parentes e das informações de saúde;
- A **edição do cadastro**, para corrigir ou atualizar as informações de um paciente já cadastrado;
- O **cadastro anual**, que confirma a cada ano que o paciente continua sendo atendido e atualiza suas informações daquele período.

Durante a apresentação, as voluntárias acompanharam cada etapa, tiraram dúvidas e compararam os campos do sistema com as fichas em papel que usam no dia a dia. Essa comparação mostrou situações reais em que o sistema impedia o cadastro de pacientes:

- **Certidão de nascimento:** o sistema exigia um número com 32 dígitos, mas alguns pacientes têm certidões antigas, com menos dígitos. Na prática, esses pacientes não podiam ser cadastrados;
- **RG:** o sistema aceitava apenas o formato com 7 dígitos, mas já existem alunos com o RG novo, que tem 9 dígitos;
- **NIS:** o campo do Número de Identificação Social (NIS) era obrigatório, mas nem todos os atendidos têm essa informação no momento do cadastro.

Esses pontos foram registrados pela squad e já foram corrigidos no sistema. O retorno das voluntárias foi essencial para entender que o cadastro precisa se adaptar aos documentos que as famílias realmente têm, e não o contrário.

<p align="center">
  <img src="imagens/visita-apae/foto-01.jpeg" alt="Apresentação do sistema às voluntárias" width="100%">
</p>

*Figura 12 — Apresentação do cadastro de pacientes a uma voluntária da APAE*

<p align="center">
  <img src="imagens/visita-apae/foto-02.jpeg" alt="Voluntária utilizando o sistema" width="40%">
  &nbsp;&nbsp;
  <img src="imagens/visita-apae/foto-03.jpeg" alt="Equipe e voluntárias da APAE" width="40%">
</p>

*Figuras 13 e 14 — Voluntária cadastrando um paciente no sistema a partir da ficha em papel, e registro da squad com a equipe da APAE*

### 5.2 Visita 2 — 03/12/2026

**Participantes:** Aline Mouzinho da Silva e Valdênio Pantaleão dos Santos

**Objetivo:** apresentar os ajustes feitos no sistema, cadastrar as fichas em papel dos alunos e levantar novas necessidades.

A squad voltou à APAE para mostrar à voluntária os ajustes combinados na visita anterior. O principal foi a retirada da obrigatoriedade de vários campos do cadastro:

- **Dados do paciente:** telefone, doenças que já teve, tipo de medicação que toma, renda familiar, vacinas tomadas e alergias;
- **Dados do parente ou responsável:** CPF, profissão e contato de emergência.

Também foi mostrado que agora é possível cadastrar a pessoa como **aluno**, como **paciente** ou como **aluno e paciente**. Antes, um aluno só podia ser cadastrado se também fosse paciente, o que impedia o cadastro de quem é apenas aluno. Além disso, o campo de encaminhamento foi retirado, porque esse documento não fica guardado na ficha da APAE.

Durante a visita, a voluntária separou as fichas de alunos de uma mesma turma. Como a rematrícula estava acontecendo naquela semana, algumas fichas não estavam disponíveis. Por isso, duas alunas foram cadastradas por completo. Outros dois alunos da mesma turma, cujas fichas já tinham sido enviadas antes à squad para testes, também foram incluídos, mas seus cadastros ficaram incompletos até que as fichas em papel estejam disponíveis.

Ao cadastrar as fichas, foram identificados documentos que existem na ficha em papel mas ainda não têm lugar no sistema, como os documentos dos responsáveis, o Cartão do Sistema Único de Saúde (SUS) e o cartão de vacinação. Esses pontos estão listados na seção 6. Também surgiram dois ajustes, para os quais foram abertas novas tarefas, **já concluídas** pela squad:

- **Currículo e termo de voluntariado:** passaram a ser opcionais no cadastro de profissionais;
- **Registro anual:** antes, ao editar as vacinas ou as alergias no registro de um ano, a alteração aparecia também nos registros dos outros anos. Agora cada ano guarda as suas próprias informações.

<p align="center">
  <img src="imagens/visita-apae-2/foto-01.jpeg" alt="Squad e voluntária cadastrando alunos a partir das fichas em papel" width="45%">
  &nbsp;&nbsp;
  <img src="imagens/visita-apae-2/foto-02.jpeg" alt="Cadastro de um aluno no sistema com a ficha digitalizada ao lado" width="45%">
</p>

*Figuras 15 e 16 — Cadastro dos alunos no sistema a partir das fichas em papel, junto com a voluntária da APAE*

<p align="center">
  <img src="imagens/visita-apae-2/foto-03.png" alt="Listagem de pacientes e alunos após os cadastros da visita" width="100%">
</p>

*Figura 17 — Listagem de pacientes e alunos com os cadastros feitos durante a visita*

## 6. Próximo Semestre

Algumas necessidades levantadas na visita de 03/12/2026 não puderam ser feitas neste semestre por causa do prazo. Elas ficam para o próximo semestre:

- **Documentos dos responsáveis:** permitir anexar, de forma opcional, cópias do Registro Geral (RG), do CPF e do Cartão do SUS dos responsáveis;
- **Cartão do SUS do paciente:** permitir anexar o Cartão do SUS do paciente, de forma opcional. O documento não será pedido para quem é apenas aluno;
- **Relatórios de psicopedagogia e de psicologia:** permitir anexar esses relatórios, de forma opcional, informando apenas a data de validade de cada um;
- **Cartão de vacinação:** permitir anexar o cartão de vacinação do paciente, de forma opcional;
- **Troca de nome:** substituir o termo "Transtorno" por "Diagnóstico" no sistema.

## 7. Conclusão

Ao longo de 2026.2, o Sistema APAE evoluiu de um MVP funcional para uma ferramenta mais próxima da realidade da instituição. Os ajustes feitos a partir das conversas com as voluntárias tornaram o cadastro mais flexível. Isso vale principalmente para as famílias que não têm toda a documentação no momento do atendimento. As correções nas demais telas deixaram o uso do dia a dia mais simples e confiável.

Com as melhorias de segurança e a organização interna realizadas neste semestre, o sistema está mais protegido e preparado para continuar evoluindo junto com as necessidades da APAE.
