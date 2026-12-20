# NextDesk

Aplicativo Android de agenda, produtividade e cadernos digitais para tablets (10" ou mais),
com biblioteca de templates empresariais, editor de páginas, exportação em PDF, backup local
e funcionamento 100% offline. Sem login, sem servidor, sem nuvem.

**Estado atual: v1.10.0** (as 10 fases concluídas, mais 8 templates novos): todas as 10 fases do plano concluídas. Veja `docs/TESTES.md` para o que foi testado de verdade e o que ainda depende de teste no aparelho.

## Requisitos
- Android 10 (API 29) ou superior; foco em tablets.
- Para compilar: JDK 17 e Android SDK 34 (Android Studio Koala ou mais novo).

## Tecnologias
Kotlin 2.0, Jetpack Compose, Material Design 3, MVVM com camadas em estilo Clean Architecture,
Room (SQLite), DataStore, Coroutines e Flow, Navigation Compose, Coil.

## Estrutura (`app/src/main/java/com/nextdesk/app`)
| Pasta | Função |
|---|---|
| `core/` | contêiner de dependências, tema (paleta Nexus), preferências (DataStore) |
| `database/` | Room: entidades, DAOs, `AppDatabase` (esquemas exportados em `app/schemas`) |
| `data/` | repositórios que isolam o Room da interface |
| `domain/` | regras de negócio puras (sem Android), com testes unitários |
| `navigation/` | destinos, menu lateral adaptativo e grafo de navegação |
| `ui/<módulo>/` | dashboard, agenda, notebooks, editor, templates, tasks, documents, settings |
| `backup/`, `export/`, `notifications/` | contratos dos módulos das fases 6, 7 e 8 |

Documentos: `docs/ARQUITETURA.md`, `docs/IDENTIDADE_VISUAL.md`, `docs/ROTEIRO.md`, `docs/TESTES.md`.

## Compilar
```
./gradlew testDebugUnitTest
./gradlew assembleDebug
```
O APK sai em `app/build/outputs/apk/debug/`. No GitHub, o workflow **Android CI** compila a cada
push e publica o APK em *Releases* (tag `build-N`).

## Instalar
Copie o APK para o tablet, abra e permita a instalação de fontes desconhecidas quando o Android pedir.

## Histórico de versões
- **0.1.0**: estrutura do projeto, identidade visual Nexus, banco Room (9 entidades), navegação
  com menu lateral adaptativo, dashboard inicial, tema claro/escuro/automático, abertura animada.
- **0.2.0**: cadernos com pastas, categorias, capa colorida e favoritos; páginas (adicionar, duplicar, reordenar, excluir);
  agenda mensal, semanal e diária com criação e edição de compromissos; categorias iniciais.
- **0.3.0**: editor de páginas: caneta, marca-texto, borracha por objeto, texto, selecionar e mover, desfazer e refazer,
  zoom com pinça, rejeição de palma, fundos (branco, pautado, quadriculado, pontilhado), navegação entre páginas
  e salvamento automático em elementos estruturados.
- **0.4.0**: editor, parte 2: formas (retângulo, elipse, linha, seta), tabelas editáveis, imagens da galeria e da câmera,
  checklists com marcação por toque, assinatura desenhada, campo de data, cabeçalho e rodapé com {pagina}, {total} e {data},
  redimensionar pela alça, duplicar elemento, escolha de papel (A4, A3, A5, Carta) e orientação.
- **0.5.0**: biblioteca de templates: SIPOC, diagrama de tartaruga, FMEA (AIAG & VDA), plano de controle, relatório A3, APQP, controle de PPAP,
  instrução de trabalho, ficha de processo, dashboard de indicadores, matriz de riscos, Gantt, 5W2H, ata de reunião, lista de tarefas e páginas
  em branco, pautada, quadriculada e pontilhada. Todo template vira elementos editáveis do editor. Busca, grupos, miniaturas, personalizar (cópia),
  renomear, excluir, salvar página como template, compartilhar e importar arquivo .nextdesk-template.json.
- **0.6.0**: tarefas e atividades (filtros pendentes, hoje, atrasadas, concluídas), prioridade, situação, prazo com hora, categoria;
  repetição diária, semanal, mensal e anual em tarefas e compromissos (concluir uma tarefa repetida cria a próxima);
  lembretes por notificação (na hora, 5, 15, 30 min, 1 hora ou 1 dia antes) que voltam depois de reiniciar o aparelho.
- **0.7.0**: exportar em PDF o caderno todo (botão no caderno) ou a página aberta (menu de papel do editor). Texto, traços, formas, tabelas,
  checklists e assinaturas saem em vetor; imagens são embutidas. Escolha de folha e orientação, margem de 0 a 30 mm, cabeçalho e rodapé com
  {pagina}, {total} e {data}, numeração, fundo (pauta, quadriculado, pontilhado) opcional. Salva num arquivo à escolha ou compartilha.
- **0.8.0**: em Configurações, criar backup (ZIP com banco, imagens e manifesto com SHA-256 de cada arquivo), compartilhar e restaurar.
  Antes de restaurar o app confere tudo e mostra data, versão e quantidade de imagens; os dados atuais ficam guardados em
  `files/backups/antes-da-restauracao.zip` e o app reinicia ao terminar.
- **0.9.0**: Configurações em duas colunas. Aparência: tema, cor de destaque (5) e tamanho do texto. Agenda: primeiro dia da semana, formato de data
  e atalhos de notificação/alarmes. Editor: espessura inicial da caneta e "só a caneta desenha". Armazenamento: espaço usado e limpeza de temporários.
  Backup: automático (diário ou semanal, guarda os N mais novos) e histórico no aparelho com restaurar, compartilhar e excluir. Segurança: senha
  (PBKDF2), biometria, bloqueio ao voltar após 15 s, 1 ou 5 min, proteção de tela e confirmação ao excluir tarefas e compromissos. Sobre:
  desenvolvedor, versão, compilação, direitos, licenças, histórico e política de privacidade.
- **1.0.0**: 83 testes unitários (recorrência, lembretes, templates, codec dos elementos, layout do PDF, backup, senha, bloqueio, formatos) executados e passando; `formatBytes` isolado para teste; documentação final.
- **1.1.0**: oito templates novos do PDF de sugestões: Indicadores OEE (com cálculo guiado), PCP, Auditoria de processo, Auditoria de produto, Relatório 8D, 5 Porquês, Diagrama de Ishikawa (6M) e RNC. Biblioteca com 26 modelos.
- **1.1.1**: abertura animada contínua de 3 s (a tela do sistema fica só com o fundo azul e a animação assume sem troca de imagem; um toque pula); correção do texto do módulo Documentos.
- **1.1.2**: abertura trocada pelo modelo "pulso rápido" (~1,3 s): o ícone surge, o N é traçado, um anel turquesa se expande e o nome aparece. Um toque pula.
- **1.2.0**: tela Documentos funcional (todos os cadernos, busca, favoritos, abrir e exportar em PDF); APK de depuração assinado com chave fixa (`app/debug.keystore`), para que uma versão nova instale por cima da anterior sem desinstalar.
- **1.3.0**: layout em retrato: o menu fixo largo só aparece com o tablet deitado; em pé vale o estilo escolhido em Configurações > Aparência (trilho de ícones, menu que abre e fecha ou barra inferior com "Mais"). Configurações em retrato viram lista de categorias e detalhe em tela cheia. Opções de chips e cores quebram linha em vez de cortar.
- **1.4.0**: editor com 6 pincéis (esferográfica, tinteiro, pincel, caligrafia de pena chata, lápis, ponta porosa) mais marca-texto, pressão da caneta, modo "Só caneta" ou "Caneta + dedo", e barra de ferramentas em duas linhas que pode ficar em cima ou embaixo.
- **1.5.0**: visual estilo Samsung Notes: cantos mais arredondados, início com cartão em degradê (próximo compromisso), atalhos e cadernos em cartões pastel, capas em degradê e 4 paletas novas (Aurora, Oceano, Sunset, Rosa).
- **1.6.0**: canetas completas: 10 pincéis (novos: aquarela, neon, giz de cera, spray), seletor de cor livre com opacidade, hexadecimal e cores recentes, espessura de 0,5 a 24, estabilizador de traço e canetas favoritas.
- **1.7.0**: ferramentas do editor: borracha parcial (corta só o pedaço tocado), régua (traço reto preso a 15 graus), formas automáticas (linha, retângulo e elipse à mão viram formas limpas), copiar, recortar e colar (também entre páginas) e trazer para frente ou enviar para trás.
- **1.8.0**: Configurações completas do editor (pincel e espessura iniciais, estabilizador, modo da caneta, botão da S Pen como borracha, borracha parcial e tamanho, ângulo da régua, formas automáticas, posição da barra, papel, orientação e fundo das páginas novas), opção de desligar a animação de abertura, que agora dura cerca de 2,4 s.
