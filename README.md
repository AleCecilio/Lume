# Lume

Aplicativo Android nativo de **diário de voz e anotações**, escrito em Java com persistência em SQLite. Os registros são organizados em sub-diários (cadernos) e podem ser folheados como páginas de um diário de papel.

![Java](https://img.shields.io/badge/Java-17-ED8B00?logo=openjdk&logoColor=white)
![Android SDK](https://img.shields.io/badge/Android%20SDK-24%E2%80%9336-3DDC84?logo=android&logoColor=white)
![SQLite](https://img.shields.io/badge/SQLite-nativo-003B57?logo=sqlite&logoColor=white)
![ViewPager2](https://img.shields.io/badge/ViewPager2-1.1.0-4285F4)
![Material Design](https://img.shields.io/badge/Material%20Design-3-757575?logo=materialdesign&logoColor=white)

Trabalho final da disciplina de **Programação III** (Sistemas de Informação — UEMG, Unidade Passos).

---

## Sobre o projeto

O Lume permite gravar pequenos áudios pelo microfone, dar um título a cada um, escrever uma nota junto da gravação e guardar tudo em cadernos separados por assunto (faculdade, ideias rápidas, diário pessoal, treinos etc.). O visual mistura a base escura do app com detalhes de couro marrom e dourado envelhecido, como um caderno antigo.

### Funcionalidades

- **Estante de sub-diários:** criação, edição e exclusão de cadernos, cada um com nome, descrição e cor de etiqueta. A cor escolhida tinge a capa ilustrada do caderno.
- **Modo Caderno:** os registros viram páginas em um `ViewPager2`, com animação de virar página (`PageTransformer`), setas laterais, indicador "Página X de Y", player completo e bloco de notas pautado.
- **Modo Lista:** visão rápida em cards, com play, barra de progresso, favorito e menu de ações.
- **Gravação e reprodução de áudio:** `MediaRecorder` com pausar/retomar e cronômetro; um único `MediaPlayer` compartilhado entre as telas.
- **Anotações com salvamento automático:** o texto é gravado no SQLite a cada alteração.
- **Busca em tempo real:** filtra por título ou texto da anotação.
- **Ordenação:** mais recente, mais antiga, favoritos primeiro e título (A-Z), além da escolha do modo de exibição (preferência lembrada entre as aberturas).
- **Diário de Favoritos:** card que aparece na estante enquanto existir ao menos um registro favoritado, reunindo os favoritos de todos os cadernos. Cada página mostra o endereço de origem (`Diário Geral • Página 3`).
- **Compartilhamento:** envio do arquivo `.m4a` por outros apps via `FileProvider`.
- **Confirmação antes de excluir:** vale para registros e para sub-diários (os arquivos de áudio também são removidos).

---

## Telas do Aplicativo

| Estante inicial de cadernos e Favoritos | Visão interna em modo Caderno |
| :---: | :---: |
| ![Estante inicial de cadernos](screenshots/estante_inicial.jpeg) | ![Visão interna em modo Caderno](screenshots/visão_interna_modo_caderno.jpeg) |

| Menu retrátil de Exibição e modo Lista | Criação de novo sub-diário |
| :---: | :---: |
| ![Menu retrátil de Exibição](screenshots/menu_retrátil_de_exibição.jpeg) | ![Criação de diário](screenshots/criação_de_diário.jpeg) |

---

## Arquitetura e estrutura de pastas

O projeto usa Views tradicionais em XML, sem Jetpack Compose e sem bibliotecas de injeção de dependência. As telas conversam com o banco por uma classe `SQLiteOpenHelper` e os adapters delegam as ações para a Activity por meio de uma interface.

```
app/src/main/
├── AndroidManifest.xml
├── java/br/com/uemg/prog3/voicelog/
│   ├── MainActivity.java          # estante de sub-diários
│   ├── DiarioActivity.java        # caderno/lista, busca, ordenação, gravação
│   ├── DatabaseHelper.java        # SQLiteOpenHelper e consultas
│   ├── DiarioModel.java           # modelo do sub-diário
│   ├── AudioModel.java            # modelo do registro de voz
│   ├── DiarioAdapter.java         # capas da estante
│   ├── AudioPageAdapter.java      # páginas do caderno (ViewPager2)
│   ├── AudioListAdapter.java      # modo lista
│   ├── AudioActionListener.java   # ações vindas dos adapters
│   ├── PlayerController.java      # MediaPlayer único
│   ├── VoiceRecorder.java         # MediaRecorder (pausar/retomar)
│   ├── PageFlipTransformer.java   # animação de virar página
│   └── LinedEditText.java         # EditText com linhas de caderno
└── res/
    ├── layout/    activity_main, activity_diario, item_diario,
    │              item_page_diario, item_audio, dialog_diario,
    │              bottom_sheet_record
    ├── drawable/  capas, lombada, moldura, folha, botões e ícones vetoriais
    ├── font/      petit_formal_script.ttf
    ├── mipmap-anydpi-v26/  ícone adaptativo
    ├── values/    colors, strings, themes
    └── xml/       file_paths.xml (FileProvider)
```

---

## Modelagem do banco de dados (SQLite)

Banco `voicelog.db`, criado por `DatabaseHelper` (`SQLiteOpenHelper`). No primeiro `onCreate` já é inserido o sub-diário padrão **Diário Geral**.

### `diarios`

| Coluna | Tipo | Observação |
|---|---|---|
| `id` | INTEGER | chave primária, autoincremento |
| `nome` | TEXT | obrigatório |
| `descricao` | TEXT | opcional |
| `cor_etiqueta` | TEXT | cor em hexadecimal (ex.: `#81B64C`) |
| `data_criacao` | TEXT | `yyyy-MM-dd HH:mm:ss` |

### `registros_voz`

| Coluna | Tipo | Observação |
|---|---|---|
| `id` | INTEGER | chave primária, autoincremento |
| `diario_id` | INTEGER | chave estrangeira para `diarios(id)` |
| `titulo` | TEXT | obrigatório |
| `anotacao_texto` | TEXT | nota escrita junto do áudio |
| `caminho_arquivo` | TEXT | caminho do `.m4a` no armazenamento privado do app |
| `data_hora` | TEXT | `yyyy-MM-dd HH:mm:ss` |
| `duracao_ms` | INTEGER | duração em milissegundos |
| `favorito` | INTEGER | 0 ou 1 (padrão 0) |

### Relacionamento

`registros_voz.diario_id` referencia `diarios.id` com `ON DELETE CASCADE` (as chaves estrangeiras são ativadas em `onConfigure`). Como o SQLite não remove arquivos, `excluirDiario()` apaga os `.m4a` por código antes de excluir o diário.

O diário de **Favoritos** é virtual: não existe na tabela `diarios`. Ele é montado por uma consulta que junta `registros_voz` e `diarios` para trazer o nome do diário de origem e o número da página (posição do registro na ordem "mais recente" do próprio diário).

---

## Como executar

1. Clone o repositório:
   ```bash
   git clone https://github.com/AleCecilio/Lume.git
   ```
2. Abra a pasta do projeto no **Android Studio** (versão estável mais recente).
3. Aguarde o **Sync** do Gradle terminar (JDK 17 ou superior).
4. Conecte um celular com depuração USB ativada ou inicie um emulador. O microfone do emulador precisa estar habilitado em *Extended controls > Microphone*; em aparelho físico a gravação é mais confiável.
5. Clique em **Run ▶** e permita o acesso ao microfone quando o app pedir.

Requisitos: `minSdk 24`, `compileSdk 36`, Java 17.

---

## Créditos

- Fonte **Petit Formal Script** (Pablo Impallari), distribuída sob a SIL Open Font License.

---

## Autor

**Alessandro Moreira Cecilio**
Sistemas de Informação — UEMG (Unidade Passos)
Disciplina: Programação III
GitHub: [github.com/AleCecilio](https://github.com/AleCecilio)
