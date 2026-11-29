# RemédioCerto

Aplicativo Android que lembra a pessoa de tomar os remédios na hora certa, registra o que foi tomado e deixa um familiar acompanhar à distância. Qualquer pessoa pode usar, de qualquer idade; o cuidado com a simplicidade e a acessibilidade vem do público idoso. Projeto da disciplina de Programação para Dispositivos Móveis (IFPE Campus Belo Jardim).

Os requisitos citados (RF, RN, RNF) estão no documento de requisitos do projeto.

## 1. O que o app faz

- **Alarme na hora do remédio.** Avisos 10 e 5 minutos antes e um alarme na hora, com som e vibração que continuam até a pessoa tocar em **Tomei** ou **Adiar**. Funciona com o app fechado e com a tela bloqueada (seção 3).
- **Cadastro de medicamentos.** Sugestão de nomes enquanto digita, forma do remédio por botões, dose, horários fixos ou a cada N horas, a cada N dias, duração do tratamento (ou uso contínuo) e quanto tempo adiar.
- **Hoje e Próximos dias.** A lista das doses do dia, com o estado de cada uma (próxima, hora de tomar, atrasada, tomada, adiada, perdida), e a agenda dos dias seguintes.
- **Histórico.** Doses agrupadas por dia (tomadas, tomadas com atraso, adiadas e não tomadas) e um resumo dos últimos 7 dias.
- **Bula.** Para que serve o medicamento e o link da bula oficial da Anvisa, por um web service próprio (seção 6). A última bula consultada fica guardada para abrir sem internet.
- **Dois modos na mesma conta.** **Uso próprio** (a pessoa cadastra e acompanha os próprios remédios) e **Acompanhante** (o familiar só acompanha, sem alterar nada). A troca é feita em Configurações.
- **Vínculo por código de convite.** Quem usa o app gera um código de 8 dígitos que vale 24 horas e só pode ser usado uma vez; o familiar digita o código e passa a ver, em tempo real e só para leitura, os medicamentos e as doses.
- **Farmácias próximas.** Abre o aplicativo de mapas do celular já pesquisando farmácias.
- **Acessibilidade e conforto.** Modo de acessibilidade com letras maiores, tema automático, claro ou escuro, botão de voltar nas telas internas e tutorial no primeiro acesso, que pode ser revisto em Configurações.
- **Conta segura.** Login e cadastro por e-mail e senha, com confirmação do e-mail e recuperação de senha.
- **Funciona offline.** Os dados ficam também no celular (cache do Firestore) e os alarmes não dependem de internet.

## 2. Arquitetura de telas

O app tem 4 Activities e 11 Fragments. A interface usa ViewBinding, Navigation Component e MVVM, e a persistência é feita no Firebase (Authentication e Firestore). O Room não é mais usado.

### Activities

| Activity | Responsabilidade |
|---|---|
| **EntradaActivity** (LAUNCHER) | Aviso médico no primeiro uso, login, criação de conta, confirmação do e-mail e recuperação de senha. Quem já entrou e confirmou o e-mail vai direto para a MainActivity (RN02, RF24, RF25). |
| **MainActivity** | Hospeda o `NavHostFragment` e a navegação inferior de acordo com o modo (Uso próprio ou Acompanhante). Agenda os alarmes sempre que os medicamentos mudam e pede as permissões de avisos. |
| **AlarmeActivity** | Abre sobre a tela bloqueada na hora da dose, com nome, dose e os botões grandes "Tomei" e "Adiar". |
| **TutorialActivity** | Passo a passo mostrado no primeiro acesso e sempre que a pessoa pedir em Configurações. |

### Fragments

| Fragment | Responsabilidade |
|---|---|
| **HojeFragment** | Doses do dia, com Tomei e Adiar. Tela inicial do modo Uso próprio. |
| **ProximosDiasFragment** | Agenda dos dias seguintes, aberta a partir de Hoje. |
| **MedicamentosFragment** | Lista de medicamentos, com botão para adicionar. |
| **CadastroMedicamentoFragment** | Cadastro e edição: nome com sugestões, dose, forma, observações, horários, intervalo, duração, início do tratamento e tempo de adiamento. |
| **DetalhesMedicamentoFragment** | Dados cadastrados, bula pelo web service e opção de excluir. |
| **HistoricoFragment** | Doses por dia e resumo dos últimos 7 dias. |
| **ConfiguracoesFragment** | Modo (Uso próprio ou Acompanhante), acesso a Meu perfil e Vínculo, situação das permissões de avisos, modo de acessibilidade, tema, Farmácias, tutorial e sair. |
| **PerfilFragment** | Dados pessoais: nome, data de nascimento, sexo e contato de emergência. |
| **VinculoFragment** | Quem usa o app: gera o código de convite e vê ou revoga os vínculos. Quem acompanha: digita o código. |
| **AcompanhamentoFragment** | Visão somente leitura do familiar: doses do dia de quem ele acompanha, em tempo real. |
| **FarmaciasFragment** | Botão que abre o app de mapas pesquisando farmácias, sem pedir permissão de localização. |

### Fluxo de navegação

```
EntradaActivity ──(primeiro uso)──► Aviso médico ► Login / Criar conta ► Confirmar e-mail
       │                                                      │
       └──(já entrou e confirmou o e-mail)────────────────────┘
                              ▼
                        MainActivity  ──(1º acesso)──► TutorialActivity
   ┌────────────────────────────┴────────────────────────────────┐
   │ Modo USO PRÓPRIO                  Modo ACOMPANHANTE         │
   │ [Hoje][Remédios][Histórico]       [Acompanhamento]          │
   │ [Ajustes]                         [Ajustes]                 │
   └─────────────────────────────────────────────────────────────┘

Hoje ─► Próximos dias
Remédios ─► (+) Cadastro (novo)
         └─► item ─► Detalhes ─► Editar ─► Cadastro (edição)
Ajustes ─► Meu perfil | Vínculo | Farmácias | Tutorial | Trocar de modo | Sair
Acompanhamento (sem vínculo) ─► "Inserir código" ─► Vínculo

AlarmManager ─► AlarmeReceiver ─► aviso (10 e 5 min antes) ou alarme (na hora)
Alarme ─► notificação + AlarmeActivity + AlarmeService (som e vibração)
       ─► "Tomei" (registra e para) | "Adiar" (registra, reagenda e para)
BootReceiver ─► reagenda os alarmes depois de reiniciar, atualizar o app ou mudar o fuso
```

### Decisões de projeto

- A conta é única. O modo (Uso próprio ou Acompanhante) fica salvo na conta e é trocado em Configurações, sem sair do app. No código, o tipo `Perfil` ainda usa os nomes `IDOSO` (Uso próprio) e `FAMILIAR` (Acompanhante).
- O Acompanhante só **lê**. As regras do Firestore garantem isso no servidor: o familiar vinculado lê apenas medicamentos e registros, nunca dados pessoais, e perde o acesso na hora em que o vínculo é revogado.
- O código de convite tem 8 dígitos, vale 24 horas (`CONVITE_VALIDADE_HORAS`) e só pode ser usado uma vez. A validade e o uso único são conferidos pelo servidor (`firestore.rules`), pelo relógio do servidor, e não só no app.
- Uma dose só é "tomada" quando a pessoa confirma (RN04). Doses que passaram sem resposta aparecem como atrasadas e, depois, como não tomadas.
- Navegação com um único `nav_graph` e dois menus inferiores, um por modo. Os IDs dos itens do menu são iguais aos IDs dos destinos.
- Os repositórios são acessados por um ponto único (`data/Repositorios.kt`), então trocar a fonte de dados mexe só nesse arquivo.

## 3. Como o alarme funciona

Cada dose gera três avisos: **10 minutos antes**, **5 minutos antes** e **na hora**.

| Aviso | O que acontece |
|---|---|
| 10 e 5 minutos antes | Notificação comum de lembrete; tocar nela abre o app. |
| Na hora | Alarme: notificação de tela cheia com os botões **Tomei** e **Adiar**, `AlarmeActivity` por cima da tela bloqueada e, em paralelo, som de alarme e vibração. |

- **Agendamento (`AlarmeScheduler`).** Usa `AlarmManager.setAlarmClock` quando o app pode agendar alarmes exatos, o que mantém a pontualidade mesmo com o celular em modo de economia (Doze). Sem essa permissão, usa `setAndAllowWhileIdle`, que o Android pode atrasar em alguns minutos. A permissão `USE_EXACT_ALARM` já vem liberada a partir do Android 13; no Android 12 e 12L o app pede `SCHEDULE_EXACT_ALARM` ao usuário, e antes disso não precisa de permissão.
- **Funciona com o app fechado.** A agenda é copiada para o celular (`AgendaLocal`, em SharedPreferences) e o `AlarmeReceiver` reagenda sempre os próximos dias, mesmo que o app não seja aberto por vários dias. O `BootReceiver` refaz os agendamentos depois de reiniciar o celular, atualizar o app ou mudar o fuso horário.
- **Som e vibração (`AlarmeService`).** O som toca num serviço em primeiro plano, e não na própria notificação, porque o Android silencia o som de uma notificação quando a pessoa toca nela. O alarme só para ao tocar em Tomei ou Adiar, quando a dose é registrada de outro jeito ou depois de 5 minutos sem resposta.
- **Tomei.** Registra a dose como tomada, tira a notificação e para o alarme.
- **Adiar.** Registra a dose como adiada e agenda um novo alarme para daqui a 5, 10 ou 15 minutos, conforme o cadastro do medicamento. O adiamento vale só para aquela dose.
- **Logs.** No Logcat do Android Studio, filtre por `RemedioAlarme` para acompanhar o agendamento e o disparo dos alarmes.

### Limitações conhecidas

- Em alguns aparelhos (por exemplo, Xiaomi com HyperOS), mostrar a tela do alarme por cima da tela bloqueada exige permissões extras do fabricante. Sem elas, o alarme toca e a notificação aparece com os botões Tomei e Adiar, e a tela do alarme abre depois que a pessoa desbloqueia o celular.
- O app só roda em Android 8.0 (API 26) ou mais novo.

## 4. Estrutura de pastas e arquivos

O pacote do projeto é `com.example.remediocerto`.

```
app/
├── google-services.json            (NÃO versionar — RNF17)
├── build.gradle.kts
└── src/
    ├── main/
    │   ├── AndroidManifest.xml     (permissões, Activities, serviço e receivers)
    │   ├── java/com/example/remediocerto/
    │   │   ├── RemedioCertoApp.kt  (Application: tema salvo, canal de notificações)
    │   │   ├── ui/
    │   │   │   ├── entrada/        EntradaActivity, EntradaViewModel
    │   │   │   ├── main/           MainActivity
    │   │   │   ├── alarme/         AlarmeActivity
    │   │   │   ├── tutorial/       TutorialActivity
    │   │   │   ├── hoje/           HojeFragment, ProximosDiasFragment, ViewModels e adapters
    │   │   │   ├── medicamentos/   Medicamentos, Cadastro e Detalhes (Fragments, ViewModels, adapters)
    │   │   │   ├── historico/      HistoricoFragment, HistoricoViewModel, HistoricoAdapter
    │   │   │   ├── configuracoes/  ConfiguracoesFragment, ConfiguracoesViewModel
    │   │   │   ├── perfil/         PerfilFragment, PerfilViewModel
    │   │   │   ├── vinculo/        VinculoFragment, VinculoViewModel, VinculoAdapter
    │   │   │   ├── acompanhamento/ AcompanhamentoFragment, AcompanhamentoViewModel
    │   │   │   └── farmacias/      FarmaciasFragment
    │   │   ├── data/
    │   │   │   ├── Repositorios.kt (ponto único de acesso aos repositórios)
    │   │   │   ├── model/          Medicamento, RegistroDose, StatusDose, Vinculo, Convite, Perfil, ...
    │   │   │   ├── repository/     interfaces dos repositórios e AuthRepository
    │   │   │   ├── remote/
    │   │   │   │   ├── firestore/  implementações dos repositórios com o Firestore
    │   │   │   │   └── bulario/    BularioApi, BularioDto, RetrofitProvider, RetrofitBularioRepository
    │   │   │   └── local/          BulaCache (última bula consultada)
    │   │   ├── alarm/              AlarmeScheduler, AlarmeReceiver, AcaoDoseReceiver, AlarmeService,
    │   │   │                       BootReceiver, AgendaLocal, Lembrete, AcaoDose
    │   │   ├── notification/       NotificacaoHelper
    │   │   └── util/               Tema, TamanhoFonte, Tutorial, PermissoesHelper, EdgeToEdge, Datas, ...
    │   └── res/                    layouts, navegação, menus, strings, cores, temas (claro e escuro)
    └── test/                       testes de unidade (seção 7)

bulario-api/                        web service de bulas (Node), publicado na Vercel
firestore.rules                     regras de segurança do Firestore
gradle/libs.versions.toml           catálogo de versões das dependências
```

## 5. Como executar

1. Abra a pasta do projeto no Android Studio e aguarde a sincronização do Gradle. O projeto usa AGP 9.3.3, Gradle 9.5.0, `compileSdk` e `targetSdk` 37 e `minSdk` 26 (Android 8.0).
2. Sem configurar o Firebase o app compila, mas o login e a sincronização não funcionam. Para configurá-lo:
   - No [console do Firebase](https://console.firebase.google.com), crie um projeto e adicione um app Android com o nome de pacote `com.example.remediocerto`.
   - Baixe o `google-services.json` e coloque-o na pasta `app/`. O arquivo está no `.gitignore` e **não deve ser versionado** (RNF17).
   - Ative o login por e-mail e senha (Authentication) e crie o banco Firestore.
   - Publique as regras de segurança: cole o conteúdo de `firestore.rules` em Firebase Console > Firestore Database > Regras e publique.
3. Para testar os alarmes, use um aparelho real e conceda as permissões de notificação e de alarmes quando o app pedir (ou depois, em Configurações). Veja as limitações na seção 3.
4. Para gerar um APK de teste: Build > Build APK(s). Quem for testar deve usar dados fictícios.

## 6. Web service (bulário)

O `BASE_URL` em `RetrofitProvider.kt` deve apontar para o endereço publicado do servidor.

O app consulta um web service próprio, o **bulario-api** (pasta `bulario-api/`, publicado na Vercel), para mostrar na tela de Detalhes **para que serve** cada medicamento e o link da **bula oficial da Anvisa**. Também usa o serviço para sugerir nomes enquanto a pessoa digita no cadastro.

**Por que um servidor próprio:** o bulário da Anvisa passou a exigir autenticação e as APIs abertas de terceiros saíram do ar. Com o servidor do grupo, nenhuma chave fica dentro do app e o serviço continua no ar na apresentação. O detalhamento do servidor está em `bulario-api/README.md`.

### Como as partes se conectam

```
Cadastro (digitando "los")  ──► sugerir()  ─┐
Detalhes ("Consultar bula") ──► consultar() ─┤   BularioRepository (interface)
                                             ▼
                                  RetrofitBularioRepository
                                   │                    │
                          Retrofit + OkHttp          BulaCache
                          (HTTPS, JSON/Gson)     (SharedPreferences)
                                   │                    ▲
                                   ▼                    │ salva a cada sucesso;
                    bulario-api na Vercel               │ usa se a internet falhar
        GET /api/bulas?nome=...   GET /api/bulas/{id}
```

### Rotas do serviço (apenas GET)

| Rota | O que devolve |
|---|---|
| `GET /api/bulas?nome=losartana&pagina=1` | Lista de até 10 medicamentos do catálogo que combinam com o nome, com o princípio ativo ou com outros nomes conhecidos (sem acento e sem diferenciar maiúsculas). |
| `GET /api/bulas/{id}` | Detalhes de um medicamento: nome, princípio ativo, classe, para que serve, observação, link da bula oficial e aviso. |
| `GET /api/saude` | Mostra se o servidor está no ar. |

Erros: `400` (nome com menos de 2 letras), `404` (fora do catálogo), `405` (método diferente de GET). O catálogo atual tem 36 medicamentos (`bulario-api/data/medicamentos.json`). **Não há posologia** no serviço: a dose é sempre a da receita e da bula oficial.

### No aplicativo

| Arquivo | Papel |
|---|---|
| `data/remote/bulario/RetrofitProvider.kt` | Cria o Retrofit com a `BASE_URL` (`https://remedio-certo-eight.vercel.app/`) e tempos limite de 8 s de conexão e leitura. |
| `data/remote/bulario/BularioApi.kt` | Interface Retrofit com as duas rotas (`pesquisar` e `detalhes`), chamadas com `suspend`. |
| `data/remote/bulario/BularioDto.kt` | Formato das respostas. Todos os campos têm valor padrão, então um campo ausente não derruba o app. |
| `data/remote/bulario/RetrofitBularioRepository.kt` | Regras da consulta: monta os termos de busca, escolhe o melhor resultado, busca os detalhes, trata os erros e usa o cache. |
| `data/local/BulaCache.kt` | Guarda no celular a última bula de cada medicamento, para abrir sem internet. |
| `ui/medicamentos/DetalhesMedicamentoViewModel.kt` | Estados da bula na tela: inicial, consultando, pronta ou falha. Ignora toques repetidos durante a consulta. |
| `ui/medicamentos/CadastroMedicamentoViewModel.kt` | Sugestões de nome no cadastro, com espera de 300 ms depois da última tecla (evita uma chamada por letra). |

**Consulta da bula.** O nome cadastrado ("Losartana 50 mg") vira termos de busca: primeiro o nome sem números e unidades ("losartana"), depois só a primeira palavra. Para cada termo o app pesquisa, escolhe o resultado de nome igual (ou o primeiro), busca os detalhes e salva no cache. Todas as chamadas de rede rodam fora da thread principal (`Dispatchers.IO`).

### Quando algo dá errado

| Situação | O que o app faz |
|---|---|
| Sem internet ou servidor fora do ar, com consulta anterior salva | Mostra a última bula salva e informa a data: "Sem internet: mostrando a última consulta, feita em …". |
| Sem internet e sem consulta anterior | Explica que é preciso conectar e deixa tentar de novo. |
| Medicamento fora do catálogo (`404`) | Avisa que não foi encontrado e oferece o botão para pesquisar o nome direto no site da Anvisa. |
| Servidor com erro ou resposta inesperada | Usa o cache, se houver; senão pede para tentar de novo em instantes. |
| Sugestões de nome falham | Lista vazia. O campo continua aceitando qualquer texto digitado. |

### Segurança e limites

- Toda a comunicação usa HTTPS e não há chave de acesso dentro do app.
- A tela sempre mostra o aviso de que o conteúdo **não substitui a orientação médica** nem a bula oficial (RN02).
- O catálogo é de apoio e **deve ser revisado por um farmacêutico** antes de uso real. O app não calcula nem sugere doses.

## 7. Testes

- **App:** testes de unidade em `app/src/test/`: montagem dos termos de busca da bula, sugestões de nome, agenda dos próximos dias, agrupamento do histórico, períodos, avisos do alarme e código de convite. Para rodar: `./gradlew test` (no Windows, `gradlew.bat test`) ou, no Android Studio, botão direito em `app/src/test` > Run Tests.
- **Servidor:** `cd bulario-api && npm test` (Node 18 ou mais novo). Para testar no navegador, `npm start` e abrir `http://localhost:3000/api/bulas?nome=dipirona`.
- **Contra o servidor local no emulador:** troque a `BASE_URL` por `http://10.0.2.2:3000/` (só para esse teste, pois o endereço usa HTTP sem criptografia).
