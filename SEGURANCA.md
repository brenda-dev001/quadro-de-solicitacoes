# Segurança

A aplicação inicia em `https://localhost:8443`, com sessão segura e proteção CSRF.

## Preparar o ambiente

Mantenha a conexão PostgreSQL no `.env`, como nas etapas anteriores. Execute:

```bash
./scripts/preparar-https.sh
./mvnw spring-boot:run
```

O script cria um certificado de desenvolvimento e grava sua senha em `application-local.properties`. Ambos são ignorados pelo Git. O certificado é autoassinado: o navegador solicitará confirmação no primeiro acesso local. Em hospedagem, configure um certificado válido por `SSL_KEY_STORE` e `SSL_KEY_STORE_PASSWORD`.

## Primeiro administrador

Na configuração local, defina `ADMIN_INITIAL_ENABLED=true`, `ADMIN_EMAIL` e `ADMIN_PASSWORD`. Escolha uma senha de 8 a 32 caracteres, com maiúscula, minúscula, número e símbolo. Inicie a aplicação para criar o primeiro administrador. Depois, remova essas três configurações locais.

Se já existir um administrador, a inicialização não cria outro nem altera sua senha. O e-mail escolhido não pode pertencer a uma conta já cadastrada.

O administrador acessa **Cadastrar usuário** e escolhe o papel. O e-mail é o login. A aplicação salva senhas usando Argon2, conforme o modelo da aula. As senhas em texto das etapas anteriores são convertidas para Argon2 na primeira inicialização, preservando o acesso das contas existentes.

| Papel | Permissões |
| --- | --- |
| ADMIN | Cadastrar usuários, gerenciar categorias e consultar solicitações. |
| FUNCIONARIO | Abrir solicitações, consultar suas solicitações, comentar e cancelar seus pedidos abertos. |
| TECNICO | Consultar solicitações, assumir pedidos abertos, comentar nos próprios atendimentos e concluir os pedidos sob sua responsabilidade. |

Solicitante, técnico e autor são determinados pela sessão. Alterar esses identificadores na requisição não permite agir em nome de outra pessoa. Pedidos encerrados não recebem comentários.

O técnico pode recusar um pedido aberto ou um atendimento sob sua responsabilidade, informando uma justificativa. A recusa encerra o pedido. Durante um atendimento, o técnico responsável pode solicitar informações e deixá-lo pendente. Solicitante e técnico continuam conversando pelos comentários; a resposta não altera a situação automaticamente. Após o esclarecimento, o técnico responsável retoma o atendimento.

## Testes

```bash
./mvnw test
```

Os testes usam o perfil `test`, sem abrir um servidor HTTPS, e a conexão PostgreSQL local. Os dados dos casos de teste são revertidos ao final de cada teste. Os testes de segurança ativam os filtros reais, incluindo autenticação, autorização e CSRF.

O indicador ao lado de Solicitações conta pendências não vistas por cada participante. Abrir os detalhes marca a pendência como vista apenas para aquela pessoa. Uma nova mensagem durante a pendência notifica o outro participante. Solicitações pendentes permanecem destacadas na lista mesmo após a leitura.
