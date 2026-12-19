# Identidade visual: Nexus (proposta A)

Símbolo: folha de caderno com argolas e o N desenhado como uma pauta.

| Cor | Hex | Uso |
|---|---|---|
| Azul-noite | #14215A | fundo do ícone, menu lateral, texto |
| Azul pauta | #2F4BD0 | ação principal, N do símbolo |
| Turquesa tinta | #2DD4C4 | destaques, argolas |
| Névoa | #E8EDFF | superfícies claras |
| Cinza grafite | #475569 | texto secundário |

Tipografia prevista: Space Grotesk (títulos) e Inter (texto). As fontes ainda não estão embutidas no app
(entram com os arquivos .ttf em `res/font`); por enquanto vale a fonte padrão do Android.

Arquivos: `brand/nexus-icon.svg`, `brand/nexus-logo.svg`; ícone adaptativo em `res/drawable/ic_launcher_*.xml`
(inclui versão monocromática para ícones temáticos do Android 13+). Abertura animada de 2 s em `ui/splash`.
