# Atualização pelo app (Update)

- **Fonte:** Releases do GitHub do repositório `willianwrr1-oss/NextDesk` (precisa ser público). O endereço fica fixo em `update/AppUpdater.kt`.
- **Tag:** `v<versionName>-<versionCode>`, por exemplo `v1.10.0-29712345`. O app compara o número depois do último hífen com o `versionCode` instalado.
- **APK:** sempre com o nome fixo `NextDesk.apk`.
- **Corpo da Release:** as novidades da versão (lidas do histórico em `strings.xml`, item que começa com a `versionName`) e a linha `versionCode: N`.
- **versionCode:** o workflow calcula os minutos desde 1970 e passa com `-PversionCodeOverride`. Sempre cresce; nunca diminuir.
- **versionName:** vem de `app/build.gradle.kts`. Ao subir a versão, acrescente o item correspondente em `about_changelog` (`strings.xml`).
- **Chave de assinatura:** `app/debug.keystore` (fixa, no repositório). **Nunca trocar**: com outra chave o Android recusa a atualização e é preciso desinstalar. O resumo de cada execução do Actions mostra o SHA-256 da assinatura para comparar.
- **applicationId:** `com.nextdesk.app`, não pode mudar.
- **Instalação:** "Atualizar agora" baixa o APK dentro do app (somente https, redirecionamentos seguidos à mão), confere tamanho e nome do pacote e abre o instalador do Android (`UpdateFileProvider`, authority `${applicationId}.updates`). A confirmação final do Android sempre aparece.
- **Primeira vez:** a versão que traz este recurso precisa ser instalada manualmente (APK baixado pelo navegador). Dali em diante, as atualizações passam a ser feitas dentro do app.
- **Pasta Segura:** o app instalado lá é uma cópia separada; atualize nas duas.
- **Busca automática:** só com o app aberto ou ao voltar ao primeiro plano (manual, ao abrir, diária ou semanal com horário). Busca com o app fechado exigiria WorkManager.

## Atualização em segundo plano (1.10.1)
- **Método de download:** `AppUpdater.download` (somente https, redirecionamentos seguidos à mão, progresso no máximo a cada 250 ms). Só um download por vez.
- **Arquivo temporário:** `cache/update/NextDesk.apk`. Antes de cada download o que sobrou é apagado. Se o arquivo for pequeno demais, inválido ou de outro pacote, é apagado e o erro aparece na tela.
- **FileProvider:** `UpdateFileProvider`, authority `${applicationId}.updates`, caminhos em `res/xml/update_paths.xml`.
- **Limpeza:** `UpdateManager.cleanup()` roda toda vez que o app abre (`MainActivity.onCreate`), exceto durante um download. O Android não deixa apagar durante a instalação, então a limpeza acontece na abertura seguinte, valendo para instalação concluída ou desistência.
- **Falha:** a tela mostra o motivo real e o botão "Baixar pelo navegador"; o navegador nunca abre sozinho.
- **Avisos:** a primeira instalação com este recurso (1.10.0) é manual; o Android sempre pede a confirmação final; na Pasta Segura o app é uma cópia separada e precisa ser atualizado nas duas.
- **Conferir depois do build:** Update, ver a versão instalada, tocar em Atualizar agora, acompanhar a barra, confirmar a instalação, abrir o app e verificar que `cache/update/` ficou vazia.
