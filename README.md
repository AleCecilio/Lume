# Lume

### Diário de voz e anotações em Android nativo com estética de caderno artesanal

![Java](https://img.shields.io/badge/Java_17-ED8B00?style=for-the-badge&logo=openjdk&logoColor=white)
![Android SDK](https://img.shields.io/badge/Android_SDK_24%E2%80%9336-3DDC84?style=for-the-badge&logo=android&logoColor=white)
![SQLite](https://img.shields.io/badge/SQLite-003B57?style=for-the-badge&logo=sqlite&logoColor=white)
![ViewPager2](https://img.shields.io/badge/ViewPager2-4285F4?style=for-the-badge&logo=androidstudio&logoColor=white)
![Material Design 3](https://img.shields.io/badge/Material_Design_3-757575?style=for-the-badge&logo=materialdesign&logoColor=white)

![Status](https://img.shields.io/badge/status-conclu%C3%ADdo-blue?style=for-the-badge)
![Tipo](https://img.shields.io/badge/tipo-Acad%C3%AAmico_%2F_Portf%C3%B3lio-blueviolet?style=for-the-badge)
![Origem](https://img.shields.io/badge/origem-UEMG_%E2%80%94_Programa%C3%A7%C3%A3o_III-0B5CA8?style=for-the-badge)

[![Repositório](https://img.shields.io/badge/Reposit%C3%B3rio-AleCecilio%2FLume-181717?style=for-the-badge&logo=github&logoColor=white)](https://github.com/AleCecilio/Lume)

---

## Sobre o Projeto

O Lume é o trabalho final individual da disciplina de **Programação III** (Sistemas de Informação, UEMG, Unidade Passos). Entre os temas sugeridos no enunciado, a escolha foi o **Diário de voz**, e a pergunta que guiou o projeto foi: **como transformar gravações curtas de voz em um diário organizado, fácil de pesquisar e agradável de folhear?**

O aplicativo grava áudios pelo microfone, permite dar um título a cada um e escrever uma nota junto da gravação. Os registros ficam agrupados em sub-diários (cadernos) personalizados, que podem ser lidos como páginas de um caderno de papel ou como uma lista rápida. Tudo é guardado em SQLite, e os áudios ficam no armazenamento privado do aparelho.

O projeto percorre o ciclo completo de um app nativo: modelagem de dados, persistência com `SQLiteOpenHelper`, captura e reprodução de áudio, interface em Views tradicionais com `ViewPager2`, identidade visual própria (couro marrom, dourado envelhecido e a base escura do app) e ícone adaptativo desenhado em vetor.

---

## Escopo e Entregas

| Entrega | Descrição | Status |
| --- | --- | --- |
| Identidade visual e tipografia | Paleta escura com verde de destaque, marrom couro e dourado envelhecido, fonte Petit Formal Script nos títulos e ícone adaptativo vetorial | Concluído |
| Estante de sub-diários | Capas ilustradas em grade, com criação, edição e exclusão de cadernos, descrição e cor de etiqueta | Concluído |
| Modo Caderno (`ViewPager2`) | Páginas com animação de virar página, setas laterais, indicador de página, player e anotações pautadas | Concluído |
| Modo Lista e busca | Cards rápidos, busca por título ou anotação, filtro de favoritos e ordenação | Concluído |
| Gravação e reprodução | `MediaRecorder` com pausar/retomar e um único `MediaPlayer` compartilhado | Concluído |
| Persistência SQLite | Tabelas `diarios` e `registros_voz` com `ON DELETE CASCADE` e limpeza dos arquivos `.m4a` | Concluído |
| Diário dinâmico de Favoritos | Card virtual que aparece e some conforme os favoritos, com endereço de origem em cada página | Concluído |
| Compartilhamento (`FileProvider`) | Envio do áudio por outros aplicativos sem expor o caminho do arquivo | Concluído |

---

## Sumário

- [Lume](#lume)
    - [Diário de voz e anotações em Android nativo com estética de caderno artesanal](#diário-de-voz-e-anotações-em-android-nativo-com-estética-de-caderno-artesanal)
  - [Sobre o Projeto](#sobre-o-projeto)
  - [Escopo e Entregas](#escopo-e-entregas)
  - [Sumário](#sumário)
  - [Requisitos do Projeto](#requisitos-do-projeto)
  - [Fluxo da Aplicação](#fluxo-da-aplicação)
  - [Telas do Aplicativo](#telas-do-aplicativo)
  - [Tecnologias](#tecnologias)
  - [Arquitetura e Estrutura de Pastas](#arquitetura-e-estrutura-de-pastas)
  - [Modelagem do Banco de Dados](#modelagem-do-banco-de-dados)
  - [Funcionalidades em Detalhe](#funcionalidades-em-detalhe)
    - [Gravação e reprodução](#gravação-e-reprodução)
    - [Modo Caderno](#modo-caderno)
    - [Modo Lista e busca](#modo-lista-e-busca)
    - [Diário de Favoritos](#diário-de-favoritos)
    - [Compartilhamento](#compartilhamento)
  - [Decisões de Arquitetura e UX](#decisões-de-arquitetura-e-ux)
  - [Limitações Conhecidas](#limitações-conhecidas)
  - [Como Executar](#como-executar)
  - [Possíveis Melhorias Futuras](#possíveis-melhorias-futuras)
  - [Créditos](#créditos)
  - [Autor](#autor)

---

## Requisitos do Projeto

| Requisito do enunciado | Como o Lume atende |
| --- | --- |
| Aplicação Java com os recursos vistos em aula | Activities, `RecyclerView`, `SQLiteOpenHelper`, permissões em tempo de execução e diálogos |
| Usar recursos do equipamento | Microfone (`MediaRecorder` com a permissão `RECORD_AUDIO`), reprodução de áudio, vibração leve ao virar página e compartilhamento por `Intent` |
| Tema à escolha: Diário de voz | Gravar, titular, organizar em cadernos, renomear, excluir e reproduzir os registros |
| Entrega via GitHub, individual | Repositório [AleCecilio/Lume](https://github.com/AleCecilio/Lume) |

**Requisitos técnicos do app:** `minSdk 24` (o `pause()` e o `resume()` do `MediaRecorder` exigem API 24), `compileSdk 36`, `targetSdk 36` e Java 17.

---

## Fluxo da Aplicação

```text
UI (Activities, Adapters, LinedEditText)
  MainActivity -> DiarioActivity -> AudioPageAdapter / AudioListAdapter
        |                |
        |                |  ações do usuário (AudioActionListener)
        v                v
Controladores de mídia
  VoiceRecorder (MediaRecorder)   PlayerController (MediaPlayer)   PageFlipTransformer
        |                                   |
        v                                   v
Persistência
  DatabaseHelper (SQLite: diarios + registros_voz)
  Arquivos .m4a no armazenamento privado do app
  SharedPreferences (modo de exibição e ordenação)
```

**Navegação entre telas:**

```text
Estante (MainActivity)  ->  Sub-diário (DiarioActivity)  ->  Painel de gravação (BottomSheetDialog)
        |                          ^
        +-- card Favoritos --------+   (mesma tela, outra consulta, sem gravação)
```

---

## Telas do Aplicativo

<table>
  <tr>
    <td align="center" width="50%">
      <img src="screenshots/estante_inicial.jpeg" alt="Estante inicial com as capas dos cadernos e o card de Favoritos" width="90%">
      <p align="center"><sub>Estante inicial: capas de couro tingidas pela cor de cada caderno e o card de Favoritos.</sub></p>
    </td>
    <td align="center" width="50%">
      <img src="screenshots/visao_interna_modo_caderno.jpeg" alt="Visão interna em modo Caderno com página ilustrada, player e anotações" width="90%">
      <p align="center"><sub>Modo Caderno: página ilustrada com data, título, player e anotações pautadas.</sub></p>
    </td>
  </tr>
  <tr>
    <td align="center" width="50%">
      <img src="screenshots/menu_retratil_de_exibicao.jpeg" alt="Menu retrátil Exibição com modo de visualização e ordenação" width="90%">
      <p align="center"><sub>Menu retrátil Exibição: modo Caderno ou Lista e critérios de ordenação.</sub></p>
    </td>
    <td align="center" width="50%">
      <img src="screenshots/criacao_de_diario.jpeg" alt="Diálogo de criação de um novo sub-diário com nome, descrição e cor" width="90%">
      <p align="center"><sub>Criação de um sub-diário com nome, descrição e cor de etiqueta.</sub></p>
    </td>
  </tr>
</table>

---

## Tecnologias

| Ferramenta | Uso no projeto |
| --- | --- |
| Java 17 | Linguagem do aplicativo |
| Android SDK (`minSdk 24`, `compileSdk 36`) | Activities, permissões, ciclo de vida e `Intent` |
| SQLite (`SQLiteOpenHelper`) | Persistência de sub-diários e registros de voz |
| `ViewPager2` 1.1.0 e `PageTransformer` | Modo Caderno com animação de virar página |
| `RecyclerView` 1.4.0 | Estante de cadernos e modo Lista |
| Material Components (Material 3) | `BottomSheetDialog`, `MaterialAlertDialogBuilder` e tema escuro |
| `MediaRecorder` e `MediaPlayer` | Gravação em AAC (`.m4a`) e reprodução |
| `FileProvider` (AndroidX Core) | Compartilhamento seguro do arquivo de áudio |
| `SharedPreferences` | Preferência de modo de exibição e ordenação |
| Vector Drawables e Adaptive Icon | Ícones, capas, molduras e ícone do aplicativo |
| Petit Formal Script | Fonte dos títulos dos cadernos e do nome Lume |

---

## Arquitetura e Estrutura de Pastas

O projeto usa Views tradicionais em XML, sem Jetpack Compose e sem bibliotecas de injeção de dependência. As telas conversam com o banco por uma classe `SQLiteOpenHelper`, e os adapters delegam as ações para a Activity por meio da interface `AudioActionListener`.

```text
Lume/
├── app/
│   ├── build.gradle.kts
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── java/br/com/uemg/prog3/lume/
│       │   ├── MainActivity.java          # estante de sub-diários
│       │   ├── DiarioActivity.java        # caderno/lista, busca, ordenação e gravação
│       │   ├── DatabaseHelper.java        # SQLiteOpenHelper e consultas
│       │   ├── DiarioModel.java           # modelo do sub-diário
│       │   ├── AudioModel.java            # modelo do registro de voz
│       │   ├── DiarioAdapter.java         # capas da estante
│       │   ├── AudioPageAdapter.java      # páginas do caderno (ViewPager2)
│       │   ├── AudioListAdapter.java      # modo lista
│       │   ├── AudioActionListener.java   # ações vindas dos adapters
│       │   ├── PlayerController.java      # MediaPlayer único
│       │   ├── VoiceRecorder.java         # MediaRecorder (pausar/retomar)
│       │   ├── PageFlipTransformer.java   # animação de virar página
│       │   └── LinedEditText.java         # EditText com linhas de caderno
│       └── res/
│           ├── layout/    # activity_main, activity_diario, item_diario,
│           │              # item_page_diario, item_audio, dialog_diario,
│           │              # bottom_sheet_record
│           ├── drawable/  # capas, lombada, moldura, folha, botões e ícones
│           ├── font/      # petit_formal_script.ttf
│           ├── mipmap-anydpi-v26/  # ícone adaptativo
│           ├── values/    # colors, strings, themes
│           └── xml/       # file_paths.xml (FileProvider)
├── screenshots/            # capturas de tela usadas neste README
├── gradle/
├── build.gradle.kts
├── settings.gradle.kts
└── README.md
```

---

## Modelagem do Banco de Dados

Banco `voicelog.db`, criado por `DatabaseHelper` (`SQLiteOpenHelper`). No primeiro `onCreate` já é inserido o sub-diário padrão **Diário Geral**, para o app abrir utilizável e nenhum registro ficar órfão.

```text
diarios (1) ──────< registros_voz (N)
  id  PK              diario_id  FK -> diarios.id  ON DELETE CASCADE
```

### `diarios`

| Coluna | Tipo | Observação |
| --- | --- | --- |
| `id` | INTEGER | chave primária, autoincremento |
| `nome` | TEXT | obrigatório |
| `descricao` | TEXT | opcional |
| `cor_etiqueta` | TEXT | cor em hexadecimal (ex.: `#81B64C`) |
| `data_criacao` | TEXT | `yyyy-MM-dd HH:mm:ss` |

### `registros_voz`

| Coluna | Tipo | Observação |
| --- | --- | --- |
| `id` | INTEGER | chave primária, autoincremento |
| `diario_id` | INTEGER | chave estrangeira para `diarios(id)` |
| `titulo` | TEXT | obrigatório |
| `anotacao_texto` | TEXT | nota escrita junto do áudio |
| `caminho_arquivo` | TEXT | caminho do `.m4a` no armazenamento privado do app |
| `data_hora` | TEXT | `yyyy-MM-dd HH:mm:ss` |
| `duracao_ms` | INTEGER | duração em milissegundos |
| `favorito` | INTEGER | 0 ou 1 (padrão 0) |

### Relacionamento e exclusão

- `registros_voz.diario_id` referencia `diarios.id` com `ON DELETE CASCADE`. As chaves estrangeiras são ligadas em `onConfigure`, porque o SQLite as mantém desligadas por padrão.
- Existe um índice em `registros_voz(diario_id)` para as consultas por caderno.
- O SQLite não remove arquivos. Por isso `excluirDiario()` percorre os registros, apaga cada `.m4a` e só então exclui o diário. A exclusão de um único registro também apaga o arquivo e a linha do banco.

### Consulta virtual de Favoritos

O diário de **Favoritos** não existe na tabela `diarios`. Ele é montado por uma consulta que junta as duas tabelas e calcula a posição do registro na ordem "mais recente" do diário de origem (versão simplificada):

```sql
SELECT r.*, d.nome,
       (SELECT COUNT(*) FROM registros_voz r2
         WHERE r2.diario_id = r.diario_id
           AND (r2.data_hora > r.data_hora
                OR (r2.data_hora = r.data_hora AND r2.id > r.id))) + 1 AS pagina_origem
FROM registros_voz r
JOIN diarios d ON d.id = r.diario_id
WHERE r.favorito = 1;
```

### Preferências

| Arquivo | Chave | Conteúdo |
| --- | --- | --- |
| `lume_prefs` | `modo_paginas` | modo de exibição (Caderno ou Lista) |
| `lume_prefs` | `ordenacao` | critério de ordenação escolhido |

---

## Funcionalidades em Detalhe

### Gravação e reprodução

| Ação | O que acontece |
| --- | --- |
| Tocar em **Novo registro de voz** | Pede a permissão `RECORD_AUDIO` se necessário e abre o painel de gravação |
| Gravar, pausar e retomar | `VoiceRecorder` controla o `MediaRecorder`; o cronômetro desconta o tempo em pausa |
| **Parar e salvar** | O arquivo `.m4a` é salvo, a duração é lida do próprio arquivo e o registro é inserido no SQLite |
| Título vazio | O registro recebe o título `Registro dd/MM/yyyy HH:mm` |
| Gravação muito curta | O arquivo é descartado e o usuário é avisado |
| Sair do app durante a gravação | A gravação é pausada, porque o Android silencia o microfone em segundo plano |
| Reproduzir | `PlayerController` mantém um único `MediaPlayer`; a barra de progresso é atualizada a cada 200 ms |

### Modo Caderno

- Cada registro é uma página: cabeçalho com data, indicador "Página X de Y", título, ações (favoritar, compartilhar, renomear e excluir), player e anotações.
- A virada de página é feita por `PageFlipTransformer`: a página atual gira na lombada e a seguinte fica parada por baixo.
- As setas laterais funcionam por toque, além do gesto de arrastar, e uma vibração leve acompanha a virada.
- A pilha de folhas na lateral e a sombra da dobra indicam visualmente que o caderno pode ser folheado.
- As anotações usam `LinedEditText`, com linhas de caderno pautado alinhadas ao texto, e são salvas a cada alteração.

### Modo Lista e busca

- Cada card traz play, barra de progresso, favorito e um menu com renomear, compartilhar e excluir. Tocar no card abre aquele registro como página do caderno.
- A busca fica atrás do ícone de lupa e filtra por título ou texto da anotação em tempo real.
- O botão de estrela, ao lado da busca, filtra apenas os favoritos.
- O menu **Exibição ▾** reúne o modo de visualização (Caderno ou Lista) e a ordenação: mais recente, mais antiga, favoritos primeiro e título (A-Z).

### Diário de Favoritos

- O card **Favoritos** aparece na estante enquanto houver ao menos um registro favoritado e some sozinho quando o último for desfavoritado.
- Ao abri-lo, cada página mostra o endereço de origem, no formato `Diário Geral • Página 3`. O número corresponde à posição do registro na ordem "mais recente" do próprio diário.
- Nesse diário não há gravação, porque os registros vêm de vários cadernos. Desfavoritar uma página a remove da lista.

### Compartilhamento

O botão de compartilhar envia o `.m4a` por qualquer aplicativo instalado (mensagens, e-mail, nuvem). O arquivo é exposto por `FileProvider`, com permissão de leitura temporária, o que evita a `FileUriExposedException`.

---

## Decisões de Arquitetura e UX

| Decisão | Motivo |
| --- | --- |
| `MediaPlayer` único compartilhado (`PlayerController`) | Evita dois áudios tocando ao mesmo tempo e permite que a lista e as páginas mostrem o mesmo estado de reprodução |
| Salvamento automático das anotações | O usuário não precisa de um botão de salvar; cada alteração vai direto para o SQLite, e um indicador interno evita gravar o texto preenchido pelo próprio adapter |
| Menu retrátil **Exibição ▾** com `SharedPreferences` | Libera espaço vertical para o caderno e lembra o modo e a ordenação entre as aberturas |
| Áudio no armazenamento privado do app (`getExternalFilesDir`) | Não exige permissão de armazenamento e evita problemas de Scoped Storage |
| `SQLiteOpenHelper` em vez de Room | Segue o padrão visto em aula e mantém o projeto sem dependências extras |
| Favoritos como diário virtual | Evita duplicar registros; o card é calculado por consulta e some sozinho quando não há favoritos |
| `ViewPager2` com `PageTransformer` próprio | Dá a sensação de folhear um caderno sem biblioteca externa |
| Interface em retrato | Impede que a rotação recrie a Activity no meio de uma gravação |
| Tema escuro único | Mantém a identidade visual e simplifica os recursos |
| Importação dos dados da versão antiga | Na primeira abertura, os registros salvos em JSON na versão anterior são levados para o Diário Geral |

---

## Limitações Conhecidas

- **Ordenação e busca com acentos:** o `COLLATE NOCASE` do SQLite só ignora maiúsculas e minúsculas em letras sem acento, então a ordem A-Z e a busca tratam letras acentuadas de forma imperfeita.
- **Sem transcrição:** o app guarda o áudio, mas não converte fala em texto. A busca só enxerga o título e as anotações digitadas.
- **Sem nuvem:** os dados ficam apenas no aparelho, e desinstalar o app apaga os áudios.
- **Gravação não sobrevive ao encerramento do app:** se a Activity for destruída durante a gravação, o arquivo parcial é descartado.
- **Número da página nos Favoritos:** o endereço de origem usa a ordem "mais recente" do diário. Se o usuário trocar a ordenação, a posição exibida no próprio diário pode ser outra.
- **Migração do banco simples:** o `onUpgrade` recria as tabelas, o que apagaria os dados em uma futura mudança de esquema.
- **Interface só em retrato:** modo paisagem e tablets não foram contemplados.
- **Sem testes automatizados:** a validação foi manual, em execução no aparelho.

---

## Como Executar

1. Clone o repositório:

   ```bash
   git clone https://github.com/AleCecilio/Lume.git
   ```

2. Abra a pasta do projeto no **Android Studio** (versão estável mais recente).
3. Aguarde o **Sync** do Gradle terminar (JDK 17 ou superior).
4. Conecte um celular com depuração USB ativada ou inicie um emulador. No emulador, ative o microfone em *Extended controls > Microphone*; em aparelho físico a gravação é mais confiável.
5. Clique em **Run** e permita o acesso ao microfone quando o aplicativo pedir.

**Roteiro rápido de teste:**

1. Criar um sub-diário com nome, descrição e cor.
2. Entrar no caderno, gravar um áudio com pausa e retomada e salvar com um título.
3. Folhear as páginas, tocar o áudio e escrever uma anotação.
4. Favoritar uma página e conferir o card **Favoritos** na estante.
5. Alternar para o modo Lista, buscar por uma palavra e trocar a ordenação.
6. Compartilhar um áudio e, por fim, excluir um registro e um sub-diário.

---

## Possíveis Melhorias Futuras

- Transcrição automática da fala com Speech-to-Text, para buscar também pelo conteúdo falado.
- Backup e sincronização em nuvem.
- Exportação de um caderno em PDF ou ZIP, com áudios e anotações.
- Busca e filtro por intervalo de datas.
- Lembretes para registrar o diário em horários escolhidos.
- Visualização da forma de onda do áudio no player.
- Layout para paisagem e tablets.
- Migrações de banco que preservem os dados entre versões.
- Testes automatizados para a camada de dados.

---

## Créditos

- Fonte **Petit Formal Script** (Pablo Impallari), distribuída sob a SIL Open Font License.
- Ícones vetoriais de interface baseados no conjunto **Material Icons** (licença Apache 2.0).

---

## Autor

**Alessandro Moreira Cecilio**

Sistemas de Informação — UEMG (Unidade Passos) · Disciplina de Programação III

[![GitHub](https://img.shields.io/badge/GitHub-181717?style=for-the-badge&logo=github&logoColor=white)](https://github.com/AleCecilio)
[![LinkedIn](https://img.shields.io/badge/LinkedIn-0A66C2?style=for-the-badge&logo=linkedin&logoColor=white)](https://www.linkedin.com/in/alessandro-cecilio/)

*Projeto desenvolvido para a disciplina de Programação III e para portfólio em desenvolvimento mobile.*
