# Levylly Pedidos

[![CI](https://github.com/levyespigue14-ux/levylly-pedidos/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/levyespigue14-ux/levylly-pedidos/actions/workflows/ci.yml)

Uma loja de roupas não pode vender a mesma última peça para duas pessoas, cobrar um cliente duas vezes nem perder um pedido quando algo cai. Este é o back-end de pedidos que trata esses três problemas, feito como projeto de portfólio; **o pagamento é simulado, nenhum dinheiro é cobrado**.

Java 21 · Spring Boot 4 · PostgreSQL · Flyway · RabbitMQ · Docker Compose · JUnit · Testcontainers

## Fluxo

```mermaid
flowchart TD
    A[POST /pedidos] --> B[Uma transação: reserva estoque,<br/>grava pedido CRIADO e o evento no outbox]
    B -->|sem estoque| X[409, nada é gravado]
    B --> C[Tarefa agendada publica no RabbitMQ]
    C --> D[Consumidor chama o pagamento simulado]
    D -->|aprovado| P[PAGO]
    D -->|recusado| K[CANCELADO e estoque devolvido]
    D -->|falha técnica, 3 tentativas| Q[Dead-letter queue]
    Q -->|gateway diz que já cobrou| P
    Q -->|não cobrou| K
    P -->|POST /pedidos/id/enviar| E[ENVIADO]
```

## Como rodar do zero

Precisa de Git e Docker. As portas 8080, 5434, 5672 e 15672 precisam estar livres.

```bash
git clone <url-do-repositorio> levylly-pedidos
cd levylly-pedidos
cp .env.example .env          # depois abra o .env e troque as duas senhas
docker compose up --build -d --wait
```

Pronto. A primeira vez demora alguns minutos, porque baixa as imagens e compila.

- Swagger (testar pelo navegador): http://localhost:8080/swagger-ui.html
- Painel do RabbitMQ: http://localhost:15672 (usuário e senha do `.env`)
- Ver o que a aplicação está fazendo: `docker compose logs -f api`
- Parar: `docker compose stop`

> As senhas valem na **primeira** subida. Se mudar o `.env` depois, o banco continua com a senha antiga. `docker compose down -v` apaga os dados do projeto e começa de novo.

## Exemplos

Produtos que já vêm no banco:

| id | produto | preço | estoque |
|---|---|---|---|
| 1 | Camiseta básica | 49,90 | 10 |
| 2 | Calça jeans | 159,90 | 5 |
| 3 | Jaqueta corta-vento | 229,90 | 1 |

O token escolhe o resultado do pagamento:

| token | o que acontece | status final |
|---|---|---|
| `tok_aprovado` | aprova | `PAGO` |
| `tok_recusado` (ou outro) | recusa, sem nova tentativa | `CANCELADO` |
| `tok_falha` | falha técnica, 3 tentativas | `CANCELADO` |

**PowerShell**

```powershell
function Novo-Pedido($token) {
  Invoke-RestMethod -Method Post http://localhost:8080/pedidos -ContentType 'application/json' `
    -Body "{`"tokenPagamento`":`"$token`",`"itens`":[{`"produtoId`":1,`"quantidade`":1}]}"
}
$aprovado = Novo-Pedido tok_aprovado
$recusado = Novo-Pedido tok_recusado
$falha    = Novo-Pedido tok_falha
Start-Sleep 8   # o pagamento roda em segundo plano
foreach ($p in $aprovado, $recusado, $falha) {
  Invoke-RestMethod "http://localhost:8080/pedidos/$($p.id)" | Select-Object id, status
}
Invoke-RestMethod -Method Post "http://localhost:8080/pedidos/$($aprovado.id)/enviar"
```

**curl (Linux, macOS, Git Bash)**

```bash
# aprovado
curl -i -X POST http://localhost:8080/pedidos -H 'Content-Type: application/json' \
  -d '{"tokenPagamento":"tok_aprovado","itens":[{"produtoId":1,"quantidade":1}]}'
# recusado
curl -i -X POST http://localhost:8080/pedidos -H 'Content-Type: application/json' \
  -d '{"tokenPagamento":"tok_recusado","itens":[{"produtoId":1,"quantidade":1}]}'
# falha técnica
curl -i -X POST http://localhost:8080/pedidos -H 'Content-Type: application/json' \
  -d '{"tokenPagamento":"tok_falha","itens":[{"produtoId":1,"quantidade":1}]}'

# use o id que veio na resposta
curl http://localhost:8080/pedidos/ID
curl -X POST http://localhost:8080/pedidos/ID/enviar   # só para pedido PAGO
```

Erros: `400` entrada inválida, `404` pedido ou produto não existe, `409` sem estoque ou status errado.

## Decisões técnicas

- **Estoque num comando só:** `UPDATE ... WHERE estoque >= quantidade` confere e baixa junto. O banco ainda recusa estoque negativo.
- **Outbox:** o evento é gravado na mesma transação do pedido. Só é marcado como enviado quando o RabbitMQ confirma e consegue entregar numa fila.
- **Idempotência:** o consumidor trava o pedido e só cobra se ele estiver `CRIADO`. O `pedidoId` é a chave no gateway, então repetir não cobra de novo.
- **Recusa não é falha:** recusa cancela na hora; falha técnica tenta 3 vezes, esperando 1 s e depois 2 s.
- **Consultar antes de cancelar:** um erro no banco não prova que o cliente não foi cobrado.
- **Gateway atrás de uma interface:** `GatewayPagamento` permite trocar o simulado por um de verdade.
- **Flyway e `ddl-auto: validate`:** as tabelas vêm de arquivos SQL; o Hibernate só confere.
- **Preço:** vem do banco, nunca de quem compra, e é copiado no item do pedido.
- **Camadas:** `api`, `service`, `domain`, `repository`, `messaging`, `payment`. Um projeto só.

## Testes

```bash
./mvnw verify          # Windows: .\mvnw.cmd verify
```

Precisa de Java 21 e do Docker ligado (o Testcontainers sobe PostgreSQL e RabbitMQ descartáveis).

**29 testes, 86 execuções, 0 falhas.** A diferença vem das repetições: a disputa da última peça roda 50 vezes, a dos avisos de pagamento simultâneos 5 vezes, e dois testes rodam uma vez para cada valor (2 e 4 valores).

### "Estraguei de propósito"

Um teste só vale se falhar quando o código está errado. Quebrei cada proteção, rodei o teste e restaurei:

| O que quebrei | O teste |
|---|---|
| Conferir o estoque antes e baixar depois | reprovou 50 de 50 disputas |
| Tirar a transação da criação do pedido | reprovou 4 de 4 (estoque 3 em vez de 5) |
| Cobrar sem travar o pedido | reprovou 5 de 5 |
| Marcar como enviada uma mensagem devolvida | reprovou |
| Cancelar sem consultar o gateway | reprovou (ficou `CANCELADO`) |
| Descartar a mensagem da dead-letter queue | reprovou |

## Limites conhecidos

- **Pagamento simulado.** Não há integração com nenhum meio de pagamento.
- **Sem autenticação:** qualquer pessoa com acesso à API cria, consulta e envia pedidos.
- **Trava durante a cobrança:** um gateway lento segura a linha do pedido e uma conexão do banco.
- **Pedido válido pode ser cancelado:** se o banco falhar 3 vezes antes da cobrança, o pedido é cancelado quando o banco voltar. Ninguém é cobrado.
- **Gateway simulado em memória:** reiniciar a aplicação apaga as cobranças. Um pedido cobrado e ainda não gravado como `PAGO` poderia ser cancelado, ou cobrado de novo. Um gateway real guarda isso do lado dele.
- **Um pagamento por vez:** há um consumidor só, e a espera entre tentativas (1 s + 2 s) atrasa os próximos.
- **Mensagem pode chegar duas vezes** (entrega "pelo menos uma vez"). O consumidor aguenta.
- **Outbox:** confere a cada 1 s, então há um pequeno atraso, e as linhas enviadas não são apagadas.
- **Dead-letter sem limite:** se o banco ou o gateway não voltarem, a mensagem é tentada para sempre e segura as de trás.
- **Mensagem ilegível é descartada**, só com registro no log.
- **Sem rotas de produtos:** não dá para cadastrar nem listar produtos pela API.
- **CI ainda não executado:** o arquivo está pronto, mas o projeto não foi publicado.
