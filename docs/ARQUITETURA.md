# Arquitetura

- **MVVM**: cada tela tem um `ViewModel` que expõe `StateFlow`; a interface (Compose) só observa e dispara ações.
- **Camadas**: `ui` → `data` (repositórios) → `database` (Room). `domain` guarda regras puras, testáveis sem Android.
- **Dependências**: `AppContainer` cria banco, repositórios e preferências sob demanda (injeção manual, sem biblioteca).
- **Dados**: tudo em Room/SQLite local. Conteúdo de páginas e templates é guardado como elementos estruturados
  (`PageElement.payload` em JSON), nunca como imagem achatada.
- **Versão estrutural**: `Notebook`, `NotebookPage`, `PageElement` e `Template` têm `schemaVersion`; ao mudar o formato
  do conteúdo, um migrador lê a versão antiga e converte.
- **Migrações do banco**: subir `version` em `AppDatabase`, criar a `Migration` e commitar o novo JSON em `app/schemas`.
- **Integridade referencial**: chaves estrangeiras com `CASCADE` (páginas e elementos seguem o caderno) e `SET_NULL`
  (categoria ou caderno removidos não apagam eventos e tarefas).
- **Navegação**: menu lateral permanente a partir de 840 dp de largura; retrátil abaixo disso. O app não usa modo
  borda a borda, então nunca desenha sob as barras do Android.
- **Offline**: sem permissão de internet no manifesto.

## Editor de páginas
- Coordenadas em pontos de página (A4 = 595 x 842). A tela aplica zoom e deslocamento só na hora de desenhar.
- Cada traço, texto, forma, imagem, tabela, checklist, assinatura, data e cabeçalho/rodapé é um `EditorElement`, gravado em `page_elements` com `payload` JSON (`ElementCodec`).
  Elementos de tipos que esta versão não conhece são preservados ao salvar.
- Desfazer e refazer guardam instantâneos da lista de elementos (até 100); como os elementos são imutáveis, o custo é baixo.
- Salvamento automático: 0,8 s depois da última mudança, ao pausar o app, trocar de página e ao sair do editor. A gravação
  troca todos os elementos da página numa transação do Room (tudo ou nada) e roda num escopo que sobrevive à tela.
- Gestos: um toque desenha (ou move a tela se "só caneta" estiver ligado e o toque for de dedo); dois dedos dão zoom e arrasto.

### Elementos do editor (v0.4.0)
- Tipos gravados em `page_elements.type`: STROKE, TEXT, SHAPE, IMAGE, TABLE, CHECKLIST, SIGNATURE, DATE_FIELD, HEADER, FOOTER.
  Posição e tamanho ficam nas colunas `x`, `y`, `width`, `height`; o restante vai no `payload` JSON.
- Imagens: o arquivo fica em `filesDir/images` (reduzido a 2000 px no lado maior, com rotação EXIF aplicada) e o elemento guarda
  só o nome. Fotos da câmera passam por `cacheDir/camera` (FileProvider) e o temporário é apagado depois da importação.
  O backup (Fase 8) precisa incluir a pasta `images`.
- Redimensionar: a alça no canto inferior direito do elemento selecionado chama `resized()`, que escala fonte (texto, data),
  pontos (traço), colunas e linhas (tabela) ou mantém a proporção (imagem, assinatura). O gesto só vira um passo de desfazer ao soltar.
- Cabeçalho e rodapé: um de cada por página; aceitam {pagina}, {total} e {data}. Não são selecionáveis; edite-os pelo menu Inserir.
- Tabela: linhas e colunas pelo diálogo de edição; o texto da célula é cortado na altura da linha (aumente pela alça).
- Assinatura: traços normalizados de 0 a 1 dentro da caixa, então escalam sem perder qualidade.

## Templates (v0.5.0)
- Templates embutidos são definidos em código (`domain/templates/BuiltInTemplates.kt`) com o `PageBuilder`, que gera os mesmos
  `EditorElement` do editor (tabelas, formas, textos, checklists). Não ficam no banco, então novos modelos chegam por atualização do app.
- Templates do usuário ficam na tabela `templates` (`groupName = MEUS`, `structureJson`). A estrutura é: papel, orientação, fundo e as linhas
  de `page_elements` (tipo, posição, tamanho e payload), o que permite guardar qualquer elemento, inclusive os que esta versão não conhece.
- Usar um template cria uma página (num caderno novo ou existente) e copia as linhas para `page_elements` numa única transação.
- Compartilhar grava um `.nextdesk-template.json` em `cacheDir/shared` (FileProvider) e abre a folha de compartilhamento; importar lê o mesmo formato.
- Testes: `BuiltInTemplatesTest` confere que todo elemento cabe na página, que as tabelas têm células consistentes e que o JSON volta igual.

## Tarefas, repetição e lembretes (v0.6.0)
- Sem mudança no banco: `Task.recurrenceRule/reminderAt` e `AgendaEvent.recurrenceRule/reminderMinutes` já existiam na versão 1.
- Regra de repetição em texto: `FREQ=DAILY|WEEKLY|MONTHLY|YEARLY;INTERVAL=n;UNTIL=aaaammdd` (`RecurrenceRule`). A n-ésima ocorrência é sempre
  calculada a partir da data original, então um evento do dia 31 volta ao dia 31 depois de um mês curto.
- Eventos que se repetem ficam numa linha só; `AgendaEvent.occursOn(dia)` decide em quais dias aparecem. A consulta do DAO também traz
  eventos recorrentes que começaram antes do período visível.
- Concluir uma tarefa com repetição cria a próxima (prazo e lembrete deslocados) em `TaskRepository.setDone`.
- Lembretes: `ReminderPlanner` (puro, testado) calcula o próximo disparo; `ReminderManager` agenda via `AlarmReminderScheduler` (AlarmManager,
  exato quando permitido) com código `id*2` para compromissos e `id*2+1` para tarefas. `ReminderReceiver` mostra a notificação e refaz os
  alarmes para a próxima repetição; `BootReceiver` e `NextDeskApp.onCreate` também refazem tudo.
- Permissões: POST_NOTIFICATIONS (pedida na primeira abertura, Android 13+), RECEIVE_BOOT_COMPLETED, USE_EXACT_ALARM e SCHEDULE_EXACT_ALARM (até o Android 12L).
  Sem alarme exato o app usa alarme aproximado, que pode atrasar alguns minutos.

## Exportação em PDF (v0.7.0)
- `export/PdfLayout.kt` (puro, testado): calcula folha, escala e posição. "Tamanho da página" mantém a folha do tamanho da página
  (mais a margem); com A4, A3, A5 ou Carta o conteúdo é reduzido ou ampliado para caber dentro das margens e centralizado.
  Havendo cabeçalho, rodapé ou numeração a margem mínima é 8 mm.
- `export/PdfPageRenderer.kt`: redesenha cada elemento num `android.graphics.Canvas` do `PdfDocument`, espelhando o `EditorCanvas`
  (mesmas coordenadas em pontos, mesma curva dos traços, mesmos fundos). Texto, traços, formas e tabelas ficam em vetor.
  Imagens são lidas já reduzidas a, no máximo, o dobro do tamanho em que aparecem.
- `export/AndroidPdfExporter.kt`: lê páginas e elementos do banco, monta o PDF e grava num `Uri` (seletor de arquivos) ou num arquivo
  do cache (compartilhar via FileProvider, pasta `shared/`). Se falhar, apaga o arquivo parcial.
- `ui/export/PdfExportDialog.kt`: opções e botões Salvar como e Compartilhar. No editor, `flushAndWait()` grava a página antes de exportar.
- Limite: o PdfDocument do Android não comprime imagens como JPEG, então PDFs com muitas fotos ficam grandes.

## Backup e restauração (v0.8.0)
- Formato (`BackupArchive`, sem Android, testado na JVM): `manifest.json` (app, formatVersion, backupId, createdAt, appVersion, dbVersion e
  tamanho + SHA-256 de cada arquivo), `database/nextdesk.db` e `images/<arquivo>`.
- Validação: o manifesto precisa existir, a versão do formato não pode ser mais nova, os nomes seguem uma lista segura (sem `..` nem
  subpastas), o ZIP não pode ter arquivos fora do manifesto, cada arquivo confere em tamanho e SHA-256 (e não passa do tamanho declarado)
  e o banco começa com o cabeçalho do SQLite.
- Criar: `PRAGMA wal_checkpoint(TRUNCATE)`, cópia do banco dentro de uma transação de escrita (ninguém grava durante a cópia) e ZIP a partir da cópia.
- Restaurar (`AndroidBackupManager.restore`): copia o ZIP para o cache, extrai e confere, recusa banco de versão mais nova, guarda um
  backup de segurança dos dados atuais, fecha o Room, troca o arquivo do banco (apagando -wal e -shm) e a pasta de imagens e reinicia o app.
  A reinicialização refaz os alarmes (`rescheduleAll`).
- Não entram no backup: tema e demais configurações (DataStore). Alarmes de itens que só existiam antes da restauração podem disparar uma vez.

## Configurações, segurança e armazenamento (v0.9.0)
- `SettingsRepository` guarda tudo num único `AppPrefs` (DataStore); `update { it.copy(...) }` altera qualquer campo. O tema, a cor de destaque e
  o tamanho do texto entram em `NextDeskTheme` (o tamanho multiplica o `fontScale` do sistema).
- `AppFormats` (estado do Compose) guarda o formato de data e o primeiro dia da semana: telas que os leem se redesenham sozinhas.
  `formatDateBr`, `weekStart` e os diálogos de agenda e tarefas usam esse objeto; o PDF também.
- Senha: `PinHasher` (PBKDF2-HMAC-SHA256, 120 mil iterações, sal aleatório), `LockoutPolicy` (espera de 30 s, 60 s e 300 s depois de 5, 6 e 7+ erros)
  e `AppLock`, que vive no `AppContainer`. A tela de bloqueio cobre o app sem desmontá-lo (resultados de câmera e arquivos não se perdem);
  o conteúdo fica fora da árvore de acessibilidade enquanto bloqueado. A MainActivity é uma `FragmentActivity` por causa do BiometricPrompt.
  O contador de erros fica só em memória: reiniciar o app o zera.
- Backup automático: `NextDeskApp` confere, 8 s depois de abrir, se o intervalo passou (`AutoBackupPolicy`) e grava
  `files/backups/auto-aaaammdd-hhmm.zip`, apagando os mais antigos além do limite. O histórico lista essa pasta.
- `StorageManager`: soma banco (com -wal e -shm), imagens, backups e cache; "limpar temporários" esvazia o cache.
- Exclusões de tarefa e compromisso agora passam por `ConfirmDeleteDialog`.
