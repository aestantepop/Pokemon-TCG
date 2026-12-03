# Gastos Nubank (Android)

App simples que lê as notificações do Nubank e soma quanto você já gastou no mês.

- Conta compras no crédito e no débito, Pix/transferências enviadas e pagamentos.
- Ignora Pix recebido, compra recusada, fatura, rendimentos, etc.
- Estornos são descontados do total.
- Mostra o total do mês, o total de hoje e um limite mensal opcional.
- O mês pode começar em outro dia (ex.: o dia em que a fatura fecha).
- Tudo fica só no celular. O app não usa internet.

## Como instalar

1. No GitHub, abra **Actions → Gastos Nubank APK** e escolha a execução mais recente.
2. Baixe o artefato **GastosNubank-apk** (vem em .zip), descompacte e abra o `app-debug.apk`.
3. Deixe o Android instalar apps de fontes desconhecidas quando ele pedir.
4. Abra o app e toque em **Liberar acesso**. Ative **Gastos Nubank** na lista.
   - No Android 13 ou mais novo, se a opção aparecer bloqueada, vá em
     Configurações → Apps → Gastos Nubank → ⋮ → **Permitir configurações restritas**, e tente de novo.
5. No app do Nubank, deixe as notificações de compras e transferências ligadas.

## Limites

- O app só vê notificações que chegam **depois** que o acesso foi liberado (e as que ainda estão na barra).
  Gastos antigos podem ser adicionados com **+ Gasto manual**.
- Se o Nubank mudar o texto das notificações, algum gasto pode cair como "não contado".
  É só tocar nele para contar. Segure o item para ver o texto original.
- Alguns celulares (Xiaomi, Samsung, Motorola) fecham apps em segundo plano. Se gastos não estiverem
  aparecendo, desative a otimização de bateria do app.
