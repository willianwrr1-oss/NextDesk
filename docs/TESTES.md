# Testes e limitações (v1.0.0)

## Testes unitários (pasta `app/src/test`)
Rodam com `./gradlew testDebugUnitTest` e também a cada push no GitHub (workflow **Android CI**).

| Área | Arquivo | O que cobre |
|---|---|---|
| Recorrência e lembretes | `domain/RecurrenceTest` | repetição diária/semanal/mensal/anual, fim de mês, limite UNTIL, antecedência |
| Agenda | `domain/AgendaRangeTest` | início da semana, intervalos de mês/semana/dia |
| Editor | `domain/ElementCodecTest` | ida e volta de todos os tipos de elemento |
| Templates | `domain/templates/BuiltInTemplatesTest` | os 26 modelos cabem na página, têm células coerentes e viram elementos válidos |
| PDF | `export/PdfLayoutTest` | folha, escala, margens, nome de arquivo, redução de imagem |
| Backup | `backup/BackupArchiveTest` | ida e volta, adulteração, zip-slip, formato mais novo, banco inválido |
| Segurança e ajustes | `core/SecurityAndSettingsTest` | PBKDF2, bloqueio progressivo, relock, backup automático, formatos, `formatBytes` |
| Imagens | `core/images/ImageStoreTest` | só roda no Gradle (depende de Android) |

## O que foi executado de verdade
Na Fase 10 o código puro (sem Android) foi compilado com o compilador Kotlin 2.0.20 e os testes acima
(exceto `ImageStoreTest`) foram executados: **83 passaram, 0 falharam**. A execução usou substitutos simples de
`org.json`, JUnit e anotações do Room, porque o ambiente de desenvolvimento não alcança o Maven Central.
Dois testes tinham expectativa errada (arredondamento da folha e mínimo de 64 px na redução de imagem) e foram corrigidos; o código não mudou.

## Ainda não verificado (precisa do aparelho)
- Compilação completa com Gradle: o primeiro build no GitHub Actions pode apontar erros de telas Compose, DAOs do Room e Manifest.
- Aparência e comportamento das telas, gestos do editor, caneta e rejeição de palma.
- Saída real do PDF (`PdfDocument`) e abertura em outros leitores.
- Biometria, FLAG_SECURE e bloqueio ao voltar do segundo plano.
- Alarmes exatos no Android 12/12L (permissão especial) e retomada após reinício.
- Restauração de backup com banco grande e reinício do app.

## Limitações conhecidas
- O PDF não comprime imagens (arquivos grandes se houver muitas fotos).
- O contador de falhas da senha fica só na memória (zera ao fechar o app).
- Ao trocar o primeiro dia da semana, a agenda só recarrega os compromissos ao navegar.
- As configurações (DataStore) não entram no backup; só o banco e as imagens.
- Pesquisa global e tela de Documentos continuam como espaço reservado.
- Do PDF de sugestões ainda faltam, entre outros: gestão diária da produção, manutenção preventiva, setup, reclamações de clientes, lições aprendidas e os de engenharia.
- Os templates são folhas para preencher: o OEE mostra as fórmulas, mas não calcula sozinho.
- Sem miniaturas de página, pressão da caneta, fontes embutidas, intervalo de páginas no PDF, senha no ZIP, adiar lembrete e repetição com intervalo personalizado.
