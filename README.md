# RemédioCerto

Aplicativo Android de lembrete e controle de medicação, com acompanhamento por um familiar ou cuidador. Qualquer pessoa pode usar, de qualquer idade; o cuidado com a simplicidade e a acessibilidade vem do público idoso. Projeto da disciplina de Programação para Dispositivos Móveis (IFPE, Campus Belo Jardim).

No modo **Uso próprio**, a pessoa cadastra seus remédios e horários, recebe avisos antes da hora de tomar, ouve o alarme na hora e confirma cada dose. No modo **Acompanhante**, o familiar, depois de vinculado por um código, acompanha em tempo real, só para leitura, as doses do dia. Os dois modos ficam na mesma conta, e a troca é feita em Configurações.

**Equipe:** Victor e Pedro. **Última atualização deste documento:** 06/12/2026.

## Sumário

1. [Situação do projeto](#1-situação-do-projeto)
2. [Funcionalidades](#2-funcionalidades)
3. [Arquitetura](#3-arquitetura)
4. [Telas e navegação](#4-telas-e-navegação)
5. [Estrutura de pastas](#5-estrutura-de-pastas)
6. [Dados e segurança](#6-dados-e-segurança)
7. [Integração com o web service (bulário)](#7-integração-com-o-web-service-bulário)
8. [Alarme e avisos de dose](#8-alarme-e-avisos-de-dose)
9. [Como executar](#9-como-executar)
10. [Testes](#10-testes)
11. [Como contribuir (Git)](#11-como-contribuir-git)

## 1. Situação do projeto

| Parte | Situação |
|---|---|
| Entrada: aviso médico, cadastro e login com e-mail e senha, confirmação de e-mail, recuperação de senha | Pronto |
| Medicamentos: cadastro, edição, exclusão, horários, dias e duração do tratamento | Pronto |
| Tela Hoje, confirmação de dose (Tomei/Adiar) e Próximos dias | Pronto |
| Histórico com resumo dos últimos 7 dias | Pronto |
| Bula pelo web service (bulario-api na Vercel, com cache offline) | Pronto |
| Avisos 10 min antes e 5 min antes da dose | Pronto |
| Alarme na hora da dose: tela cheia, som e vibração até a pessoa responder (Tomei, Adiar ou Silenciar) | Pronto |
| Silenciar o alarme (na tela e na notificação) e opção de manter o silêncio ao adiar | Pronto |
| Dois modos na mesma conta (Uso próprio e Acompanhante), com troca em Configurações | Pronto |
| Vínculo por código de convite, com acompanhamento em tempo real e escolha de quem ver quando há mais de um vínculo | Pronto |
| Tema automático, claro e escuro | Pronto |
| Modo de acessibilidade (letras grandes) | Pronto |
| Tutorial guiado sobre as telas reais, no primeiro acesso e quando a pessoa pedir em Ajustes | Pronto |
| Farmácias próximas, 24 horas e Farmácia Popular (abre o app de mapas já pesquisando) | Pronto |
| Excluir a conta (em Meu perfil, com senha), apagando os dados | Pronto |
| Exportar o histórico em PDF e compartilhar | Pronto |

Entregas: **24/11** integração com o web service (entregue), **30/11** pré-apresentação, **07/12** apresentação dos pitches.

## 2. Funcionalidades

**Modo Uso próprio** (abas Hoje, Remédios, Histórico e Ajustes)

- **Alarme:** na hora da dose o celular toca e vibra, mesmo com o app fechado e a tela bloqueada, até a pessoa responder. Tomei registra a dose, Adiar repete o alarme mais tarde e Silenciar para só o som e a vibração (seção 8).
- **Hoje:** lista as doses do dia, atualizada em tempo real. Cada dose passa de "Próxima" para "Hora de tomar" e "Atrasada" sozinha. Os botões Tomei e Adiar só aparecem na hora da dose, e "Tomei" pede uma confirmação ("Sim, tomei") para um toque sem querer não registrar nada. O botão "Ver próximos dias" abre a lista até o fim do último tratamento.
- **Remédios:** lista, cadastro e edição. O nome tem sugestões vindas da bula. Cada remédio tem dose, forma, observações, horários (fixos ou "a cada N horas" a partir da primeira dose), "a cada N dias", duração (uso contínuo ou por N dias, com data de início e de fim) e o tempo de adiamento (5, 10 ou 15 minutos).
- **Detalhes:** dados do remédio, consulta da bula ("para que serve" e link da bula oficial da Anvisa), aviso de que o conteúdo não substitui a orientação médica, editar e apagar.
- **Histórico:** resumo dos últimos 7 dias e as doses registradas agrupadas por dia. O botão **Exportar em PDF** gera um relatório dos últimos 14 dias (resumo e doses, com a situação escrita por extenso) e abre a folha de compartilhar do Android (WhatsApp, e-mail, Drive...).
- **Excluir conta:** em Ajustes > Meu perfil (nos dois modos). Pede a senha e apaga a conta e os dados, sem volta (seção 6).
- **Ajustes:** modo de uso (Uso próprio ou Acompanhante), meu perfil (nome, nascimento, sexo e contato de emergência), vínculo com o acompanhante, situação dos avisos, opção de manter o alarme sem som depois de adiar, modo de acessibilidade (letras grandes), aparência (automático, claro ou escuro), farmácias próximas (abre o app de mapas), tutorial e sair.

**Modo Acompanhante** (abas Acompanhamento e Ajustes)

- **Acompanhamento:** doses de hoje da pessoa vinculada, em tempo real e somente leitura. Quem acompanha mais de uma pessoa escolhe quem ver nos botões com os nomes, no alto da tela. O Acompanhante não cadastra nem altera os remédios de ninguém.
- **Vínculo:** digita o código de 8 dígitos que a pessoa acompanhada gerou.

## 3. Arquitetura

- **MVVM** com `ViewModel` e `StateFlow` (coroutines). As telas só mostram o estado e repassam os toques; as regras ficam nas ViewModels e em funções puras, que têm testes de unidade.
- **Navigation Component**: um único `nav_graph.xml` e dois menus inferiores, um por modo. O modo (Uso próprio ou Acompanhante) fica salvo na conta e é trocado em Configurações. No código, o tipo `Perfil` ainda usa os nomes `IDOSO` (Uso próprio) e `FAMILIAR` (Acompanhante).
- **Repositórios atrás de interfaces** (`data/repository`). `Repositorios.kt` é o ponto único de acesso: trocar a fonte de dados (por exemplo, por um repositório de teste) é mudar só esse arquivo.
- **Firebase** (Authentication e Firestore) guarda os dados do usuário. O cache offline do Firestore faz o app funcionar sem internet: o que a pessoa registra fica no celular e sincroniza depois.
- **Retrofit e OkHttp** consultam o web service de bulas.
- **AlarmManager** agenda os avisos de dose, e o `BootReceiver` os agenda de novo depois de reiniciar o celular. Na hora da dose, um serviço em primeiro plano (`AlarmeService`) toca o alarme até a pessoa responder.
- **ViewBinding** em todas as telas. Os textos ficam em `strings*.xml` e os tamanhos de texto e de botão são grandes, para facilitar a leitura do idoso.

Versões principais: Android Gradle Plugin 9.3.3, `minSdk` 26 (Android 8.0), `compileSdk` e `targetSdk` 37, Material 1.14.0, Navigation 2.9.8, Retrofit 3.0.0, OkHttp 4.12.0 e Firebase BoM 34.17.0.

## 4. Telas e navegação

### Activities

| Activity | Responsabilidade |
|---|---|
| **EntradaActivity** (LAUNCHER) | Aviso médico no primeiro uso, cadastro e login com e-mail e senha (mínimo de 8 caracteres), confirmação do e-mail, recuperação de senha. Quem já está logado vai direto para a `MainActivity`. |
| **MainActivity** | Hospeda o `NavHostFragment` e a barra inferior, que muda conforme o modo. Mantém os alarmes atualizados nos dois modos, pede as permissões dos avisos no modo Uso próprio e abre o tutorial no primeiro acesso. |
| **AlarmeActivity** | Tela do alarme por cima da tela bloqueada, com nome, dose e os botões grandes Tomei, Adiar e Silenciar. É aberta pela notificação de tela cheia na hora da dose. |
| **TourGuiado** | Tutorial guiado: passa pelas abas de verdade, escurecendo a tela e iluminando a aba da vez (camada `SpotlightView`). Aparece no primeiro acesso e sempre que a pessoa pedir em Ajustes. |

### Fragments

| Fragment | Responsabilidade |
|---|---|
| **HojeFragment** | Doses do dia, Tomei/Adiar e atalho para Próximos dias. |
| **ProximosDiasFragment** | Tratamentos com data para acabar e, dia a dia, os remédios de cada dia, até o fim do último tratamento (no mínimo 7 e no máximo 90 dias). |
| **MedicamentosFragment** | Lista de remédios, com botão para adicionar. |
| **CadastroMedicamentoFragment** | Cadastro e edição de remédio, com validação dos campos e sugestões de nome. |
| **DetalhesMedicamentoFragment** | Dados do remédio, bula, editar e apagar. |
| **HistoricoFragment** | Resumo da semana e doses por dia, com o botão Exportar em PDF (`HistoricoPdf`, que usa o `PdfDocument` do Android, sem biblioteca extra). |
| **ConfiguracoesFragment** | Seções Modo de uso, Minha conta, Avisos dos remédios (só no modo Uso próprio, com a opção de manter o alarme sem som depois de adiar), Leitura e aparência e Mais (farmácias, tutorial e sair). Mostra se os avisos vão funcionar e leva às configurações do Android quando falta permissão. |
| **PerfilFragment** | Dados pessoais. Só o nome é obrigatório. No fim da tela fica o botão **Excluir minha conta**, que pede a senha. |
| **VinculoFragment** | Modo Uso próprio: gera o código e vê ou encerra vínculos. Modo Acompanhante: digita o código. |
| **AcompanhamentoFragment** | Doses de hoje da pessoa vinculada, somente leitura. Com mais de um vínculo, mostra um botão com o nome de cada pessoa para escolher quem ver. |
| **FarmaciasFragment** | Botões que abrem o app de mapas já pesquisando farmácias perto de mim, farmácias 24 horas e Farmácia Popular, sem pedir permissão de localização. |

### Fluxo

```
EntradaActivity ─► aviso médico ─► cadastro ou login ─► (e-mail confirmado) ─► MainActivity
                                                                                  │
        ┌─────────────────────────────────────────────────────────────────────────┘
        │  Modo USO PRÓPRIO: [Hoje] [Remédios] [Histórico] [Ajustes]
        │  Modo ACOMPANHANTE: [Acompanhamento] [Ajustes]
        ▼
Hoje ─► Próximos dias
Remédios ─► (+) Cadastro ─────────► salva e volta
         └─► item ─► Detalhes ─► Editar ─► Cadastro
Ajustes ─► Modo de uso | Meu perfil (com Excluir conta) | Vínculo | Farmácias | Tutorial | Sair
Acompanhamento (sem vínculo) ─► Vínculo

MainActivity ─(primeiro acesso)─► TourGuiado (camada sobre as abas)

AlarmManager ─► AlarmeReceiver ─► notificação (10 e 5 min antes) ou alarme (na hora)
Alarme ─► notificação de tela cheia + AlarmeActivity + AlarmeService (som e vibração)
       ─► Tomei (registra e para) | Adiar (registra, reagenda e para) | Silenciar (só para o som)
BootReceiver ─► agenda os avisos de novo (reinício, atualização do app, mudança de fuso)
```

## 5. Estrutura de pastas

O pacote do projeto é `com.example.remediocerto`.

```
app/src/main/java/com/example/remediocerto/
├── RemedioCertoApp.kt        Application: tema salvo, canal de notificação e repositórios
├── alarm/                    Lembrete.kt (quais avisos existem), AlarmeScheduler.kt (agenda no AlarmManager),
│                             AgendaLocal.kt (cópia local dos remédios, das doses respondidas e das silenciadas), AlarmeReceiver.kt, BootReceiver.kt,
│                             AlarmeService.kt (som e vibração até responder), AcaoDose.kt e AcaoDoseReceiver.kt (Tomei, Adiar e Silenciar)
├── notification/             NotificacaoHelper.kt (canal e notificações)
├── data/
│   ├── Repositorios.kt       ponto único de acesso aos repositórios
│   ├── model/                Medicamento, RegistroDose, DoseDoDia, Convite, Vinculo, Bula, DadosPessoais...
│   ├── repository/           interfaces (MedicamentoRepository, DoseRepository, VinculoRepository...)
│   ├── remote/firestore/     implementações com Firestore
│   ├── remote/bulario/       Retrofit: BularioApi, BularioDto, RetrofitProvider, RetrofitBularioRepository
│   └── local/                BulaCache.kt (última bula de cada remédio)
├── ui/                       uma pasta por tela: entrada, main, hoje, medicamentos, historico,
│                             configuracoes, perfil, vinculo, acompanhamento, alarme, farmacias, tutorial
└── util/                     Datas, Periodo, Tema, TamanhoFonte, Tutorial, PermissoesHelper, StatusVisual, Coletar...

app/src/main/res/             layouts, menus, navigation/nav_graph.xml, values (textos em strings*.xml)
app/src/test/                 testes de unidade (JVM)

bulario-api/                  web service de bulas (Node.js, publicado na Vercel)
firestore.rules               regras de segurança do Firestore
```

## 6. Dados e segurança

### Firestore

```
usuarios/{uid}                       perfil de uso, dados pessoais e configurações
usuarios/{uid}/medicamentos/{id}     remédios do usuário
usuarios/{uid}/registros/{id}        doses registradas (tomada ou adiada)
convites/{codigo}                    código de convite (o código é o id do documento)
vinculos/{idosoUid}_{familiarUid}    vínculo entre quem usa o app (idoso) e o acompanhante (familiar)
```

### Regras (`firestore.rules`)

- Cada pessoa lê e grava só o que está na própria conta.
- O acompanhante vinculado **só lê** os medicamentos e os registros da pessoa acompanhada (não vê os dados pessoais) e perde o acesso na hora em que o vínculo é encerrado.
- O código de convite tem 8 dígitos, vale 24 horas (`CONVITE_VALIDADE_HORAS`) e só pode ser usado uma vez. As regras aceitam no máximo 2 dias de validade. Quem decide a validade e o uso único é o servidor, com o relógio dele, e não o celular.
- Ninguém lista convites: só dá para consultar um convite sabendo o código.
- O vínculo pode ser apagado pelos dois lados (a pessoa acompanhada ou o acompanhante), o que também permite apagar tudo ao excluir a conta.

As regras precisam ser **publicadas** no Console do Firebase (Firestore Database > Regras: colar o arquivo e tocar em "Publicar").

### Excluir conta

Em Ajustes > Meu perfil > **Excluir minha conta**. O app pede a senha (o Firebase só exclui uma conta depois de confirmar a identidade) e, com internet, apaga nesta ordem: os vínculos (como pessoa acompanhada e como acompanhante), os medicamentos, os registros de dose, o documento do usuário e, por último, a conta do Firebase Authentication (`AuthRepository.excluirConta`). Depois cancela os alarmes e volta para a tela de entrada. **Não dá para desfazer.**

- Precisa de internet. Se a conexão cair no meio (o app desiste depois de 40 segundos), a conta continua existindo e dá para tentar de novo.
- Os convites gerados pela pessoa não são apagados, porque as regras não deixam listar convites. Eles vencem sozinhos em até 2 dias.
- Quem acompanhava a pessoa deixa de ver as doses dela, porque os vínculos são apagados.

### Cuidados

- O `google-services.json` e o `local.properties` **não são versionados** (estão no `.gitignore`).
- O PDF do histórico é criado no cache do app (só o último relatório fica guardado) e entregue por um `FileProvider` apenas ao app que a pessoa escolher no compartilhamento. Não precisa de permissão de armazenamento.
- O app não calcula nem sugere doses. A dose é sempre a da receita.
- O aviso de que o app não substitui a orientação médica aparece no primeiro uso e na tela de Detalhes.

## 7. Integração com o web service (bulário)

O app consulta um web service próprio, o **bulario-api** (pasta `bulario-api/`, publicado na Vercel), para mostrar na tela de Detalhes **para que serve** cada medicamento e o link da **bula oficial da Anvisa**. O serviço também sugere nomes enquanto a pessoa digita no cadastro.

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
- A tela sempre mostra o aviso de que o conteúdo **não substitui a orientação médica** nem a bula oficial.
- O catálogo é de apoio e **deve ser revisado por um farmacêutico** antes de uso real. O app não calcula nem sugere doses.

## 8. Alarme e avisos de dose

Para cada dose, o app avisa **10 minutos antes**, **5 minutos antes** e **na hora** (valores em `AVISOS_ANTES_DA_DOSE`, em `alarm/Lembrete.kt`). Os avisos de 10 e 5 minutos são notificações comuns. O aviso da hora é um **alarme**.

1. Quando o app abre, a `MainActivity` observa os medicamentos, nos dois modos. A cada mudança (remédio novo, horário editado, remédio apagado), o `AlarmeScheduler` recalcula os avisos dos **próximos 2 dias** e agenda cada um no `AlarmManager`. O agendamento usa `setAlarmClock` quando o app pode agendar alarmes exatos; sem essa permissão, usa `setAndAllowWhileIdle`, que o Android pode atrasar em alguns minutos. O cálculo respeita os mesmos dias do tratamento da tela Hoje ("a cada N dias", início e fim).
2. O app guarda uma cópia dos medicamentos no próprio celular (`AgendaLocal`, em SharedPreferences). Assim os avisos funcionam sem internet e com o app fechado.
3. Na hora marcada, o `AlarmeReceiver` age conforme o aviso e agenda de novo os próximos 2 dias. Nos avisos de 10 e 5 minutos, mostra uma notificação (os três avisos da mesma dose usam o mesmo id, então um troca o anterior; tocar nela abre a tela Hoje). Na hora da dose, mostra a notificação de tela cheia com os botões Tomei e Adiar, abre a `AlarmeActivity` por cima da tela bloqueada e inicia o `AlarmeService`.
4. O som e a vibração ficam no `AlarmeService`, um serviço em primeiro plano, e não na notificação, porque o Android silencia o som de uma notificação quando a pessoa toca nela. O alarme para quando a pessoa toca em Tomei, Adiar ou Silenciar (na notificação ou na tela do alarme), quando a dose é registrada de outro jeito (por exemplo, na tela Hoje) ou depois de 5 minutos sem resposta. Enquanto toca, aparece também uma notificação pequena e silenciosa, "Alarme de medicação tocando", exigida pelo Android. **Silenciar** para só o som e a vibração: a dose continua esperando resposta, e os botões Tomei e Adiar seguem na notificação e na tela Hoje.
5. **Tomei** registra a dose como tomada. **Adiar** registra a dose como adiada e agenda um novo alarme para daqui a 5, 10 ou 15 minutos, conforme o cadastro do remédio; o adiamento vale só para aquela dose. Nos dois casos o alarme para e a notificação some. Se a pessoa tinha silenciado antes de adiar, o alarme que volta toca com som, a não ser que ela ligue em Ajustes a opção **Manter silenciado ao adiar**: então o novo aviso só vibra e mostra a notificação, sem som.
6. O `BootReceiver` agenda tudo de novo depois de reiniciar o celular, de atualizar o app ou de mudar o fuso horário.
7. Ao sair da conta ou excluí-la, todos os alarmes são cancelados e a cópia local é apagada.

**Permissões.** No Android 13 ou mais novo, o app pede permissão para mostrar notificações, e a permissão de alarmes exatos (`USE_EXACT_ALARM`) já vem liberada na instalação. No Android 12 e 12L, o app pergunta uma vez se a pessoa permite "Alarmes e lembretes" (sem isso, o Android pode atrasar os avisos em alguns minutos). Se faltar alguma permissão, a tela Ajustes mostra a situação e um botão que leva à tela certa do Android. A tela Hoje também mostra um aviso se as notificações estiverem desligadas.

**Limites atuais.** Quando dois remédios têm o mesmo horário, o som toca uma vez só e a tela do alarme mostra um remédio de cada vez: depois de responder a um, a tela fecha, e o som continua até o outro ser respondido (pela notificação ou pela tela Hoje). Em alguns celulares (por exemplo, Xiaomi com HyperOS), mostrar a tela do alarme por cima da tela bloqueada exige permissões extras do fabricante. Sem elas, o alarme toca e a notificação mostra Tomei e Adiar, e a tela do alarme abre depois que a pessoa desbloqueia o celular. Alguns celulares (Xiaomi, Samsung e outros) também cancelam alarmes de apps fechados quando a economia de bateria está ativa.

**Logs.** No Logcat do Android Studio, filtre por `RemedioAlarme` para acompanhar o agendamento e o disparo dos alarmes.

## 9. Como executar

1. Abra a pasta do projeto no Android Studio e aguarde a sincronização do Gradle (Gradle 9.5, AGP 9.3.3 e `minSdk` 26).
2. Configure o Firebase. Sem isso o app compila, mas o login e a sincronização não funcionam:
   - No [console do Firebase](https://console.firebase.google.com), crie um projeto e adicione um app Android com o pacote `com.example.remediocerto`.
   - Baixe o `google-services.json` e coloque na pasta `app/`. O arquivo **não deve ser versionado**.
   - Ative o login por e-mail e senha (Authentication) e crie o banco Firestore.
   - Publique as regras do arquivo `firestore.rules` (seção 6).
3. Rode o app em um aparelho real ou emulador. Para os avisos, permita as notificações e "Alarmes e lembretes" quando o app pedir. Alarmes e som funcionam melhor em aparelho real.
4. Para gerar um APK de teste: Build > Build APK(s). Quem for testar deve usar dados fictícios.
5. A bula usa o servidor da Vercel, que já está no ar. Para rodar o servidor no computador (Node 18 ou mais novo):
   ```
   cd bulario-api
   npm test
   npm start        # http://localhost:3000
   ```
   Para o emulador usar o servidor local, troque a `BASE_URL` em `RetrofitProvider.kt` por `http://10.0.2.2:3000/` (só para esse teste, e libere tráfego sem HTTPS no manifesto).

## 10. Testes

- **App:** testes de unidade (JVM) das regras principais: avisos de dose (`LembreteTest`), próximos dias (`ProximosDiasTest`), agrupamento do histórico (`HistoricoItensTest`), datas do tratamento (`PeriodoTest`), convites (`ConviteTest`), sugestões e termos de busca da bula (`SugestoesTest`, `TermosDeBuscaTest`). No Android Studio: botão direito em `app/src/test` > Run Tests.
- **Servidor:** `cd bulario-api && npm test`.

**Roteiro de teste dos avisos:** cadastre um remédio com horário uns 12 minutos à frente do relógio do celular, feche o app e bloqueie a tela. Os avisos devem chegar 10 min antes, 5 min antes e na hora. Na hora, o alarme deve tocar e vibrar até tocar em Tomei ou Adiar, mesmo depois de tocar no corpo da notificação. Para conferir os alarmes agendados: `adb shell dumpsys alarm | findstr remediocerto`. Para acompanhar no Logcat, filtre por `RemedioAlarme`.

**Roteiro de teste do PDF:** com doses no Histórico, toque em Exportar em PDF e escolha um app (por exemplo, Drive ou e-mail). Abra o arquivo: deve ter o nome da pessoa (se o perfil estiver preenchido), o período, o resumo e as doses por dia, cada uma com a situação por extenso. Sem doses no histórico, o botão não aparece.

**Roteiro de teste do Silenciar:** com o alarme tocando, toque em Silenciar (na tela ou na notificação): o som e a vibração param e Tomei e Adiar continuam disponíveis. Ligue em Ajustes a opção "Manter silenciado ao adiar", silencie e toque em Adiar: o alarme que volta deve só vibrar. Com a opção desligada, ele volta com som.

**Roteiro de teste de excluir conta:** use só uma conta de teste. Em Meu perfil, toque em Excluir minha conta e digite uma senha errada ("Senha incorreta."); depois digite a certa. O app deve voltar para a tela de entrada, o login com essa conta deve falhar e, no Console do Firebase, o usuário e os dados devem ter sumido.

## 11. Como contribuir (Git)

- Trabalhe em branches curtas (`feature/...`) e abra um Pull Request para a `main`. Nunca use `git push --force`.
- Antes do `git add`, confira o `git status`: o `google-services.json` e o `local.properties` não podem aparecer.
- A cada merge na `main`, a Vercel publica a nova versão do `bulario-api` sozinha.
