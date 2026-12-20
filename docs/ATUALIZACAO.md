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
