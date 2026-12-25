# Monitor — Rastreador de Gastos por Notificações (Android)

Aplicativo Android nativo (**Kotlin + Jetpack Compose + Room**) que monitora automaticamente notificações de compras e pagamentos (cartão de crédito, débito, Pix enviado e carteiras digitais) para mostrar quanto você gasta por mês — com armazenamento **100% local e offline**.

## Funcionalidades

- **Captura automática via `NotificationListenerService`**: detecta valores em `R$` / `BRL` e palavras-chave de compra (`compra aprovada`, `Pix enviado`, `débito`, `crédito`, `você pagou`, Google Wallet, etc.).
- **Filtros inteligentes**: ignora automaticamente Pix recebidos, estornos, faturas fechadas, promoções/cupons, limites disponíveis e compras negadas, além de deduplicar notificações repetidas.
- **Resumo mensal**: total gasto no mês, número de compras, ticket médio, divisão por método de pagamento e gráfico de gastos por dia.
- **Meta mensal opcional**: barra de progresso com alerta visual ao se aproximar ou ultrapassar o limite definido.
- **Simulador de notificações integrado**: permite testar o parser dentro do próprio app com exemplos reais (Nubank, Inter, Mercado Pago, Pix recebido) ou textos personalizados.
- **Privacidade total**: nenhum dado sai do aparelho (banco local SQLite via Room).

## Como compilar e testar

```bash
# Rodar testes unitários
gradle testDebugUnitTest

# Gerar APK de debug
gradle assembleDebug
```

O APK gerado fica em `app/build/outputs/apk/debug/app-debug.apk`.

## Como ativar no celular Android

1. Instale o APK no aparelho (Android 8.0 / API 26 ou superior).
2. Abra o **Monitor** e toque em **Permitir acesso** no banner inicial (ou vá em *Configurações → Notificações → Acesso a notificações → Monitor*).
3. Pronto! A partir desse momento, novas notificações de compras serão contabilizadas automaticamente no total do mês.
