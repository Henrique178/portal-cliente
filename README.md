# Portal do Cliente

Canal único de solicitações e documentos entre o escritório contábil e seus clientes.

**Fase 0 (fundação):** login com perfis e segundo fator, usuários por convite, empresas, carteiras,
vínculos de clientes e trilha de auditoria. Solicitações e documentos entram na Fase 1.

Java 21, Spring Boot 4.2, Thymeleaf, PostgreSQL e Flyway.

## Rodar no computador

Precisa de Java 21, Maven e Docker.

```
docker compose up -d
mvn spring-boot:run -Dspring-boot.run.profiles=dev
```

1. Abra http://localhost:8025, a caixa de e-mails de desenvolvimento, e clique no convite do administrador.
2. Crie a senha, entre em http://localhost:8080 e ative o segundo fator com um app autenticador.

No Eclipse: **Import > Existing Maven Projects**, depois rode `PortalApplication` com o argumento
`--spring.profiles.active=dev`.

## Testes

`mvn verify`, com o `docker compose` no ar. Os testes usam o banco `portal_test` em um PostgreSQL de verdade,
porque a proteção da auditoria é feita pelo próprio banco.

## Perfis

| Perfil | Vê |
|---|---|
| Administrador | Tudo; cadastra usuários, empresas, carteiras e vínculos; consulta a auditoria |
| Colaborador | Empresas ativas da sua carteira, nos setores que atende |
| Cliente gestor | Suas empresas, em todos os setores contratados |
| Cliente usuário | Suas empresas, só nos setores liberados |

Gestor ou usuário é definido por empresa, no vínculo. O segundo fator é obrigatório para a equipe e opcional
para clientes.

Toda consulta por empresa deve passar por `EmpresaRepository.VISIVEL`, que aplica essa regra no banco.

## Auditoria

Cada evento é gravado na mesma transação da ação. O banco recusa alteração e exclusão, e cada evento guarda o
hash do anterior: mexer em um evento do meio aparece em **Auditoria > Verificar integridade**.

Limite conhecido: quem tem acesso de dono ao banco pode desligar a proteção e apagar os eventos mais recentes,
ou refazer a corrente, sem que a verificação perceba. Antes de produção, use na aplicação um usuário do banco
que não seja o dono das tabelas e guarde cópias fora do servidor.

## Configuração de produção

| Variável | Uso |
|---|---|
| `PORTAL_DB_URL`, `PORTAL_DB_USUARIO`, `PORTAL_DB_SENHA` | PostgreSQL |
| `PORTAL_URL_BASE` | Endereço público com HTTPS, sem barra no fim |
| `PORTAL_CHAVE_CRIPTOGRAFIA` | `openssl rand -base64 32`. Sem ela, os segundos fatores cadastrados se perdem: guarde uma cópia segura |
| `PORTAL_SMTP_HOST`, `PORTAL_SMTP_PORTA`, `PORTAL_SMTP_USUARIO`, `PORTAL_SMTP_SENHA` | E-mail |
| `PORTAL_EMAIL_REMETENTE` | Remetente dos e-mails |
| `PORTAL_ADMIN_NOME`, `PORTAL_ADMIN_EMAIL` | Convite do primeiro administrador, só com o banco vazio |

Atrás de um proxy reverso, defina `SERVER_FORWARD_HEADERS_STRATEGY=native` para a auditoria registrar o IP real,
e garanta que a aplicação só seja acessível pelo proxy.
