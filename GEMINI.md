# Regras de Desenvolvimento — Eventos API (Antigravity & Claude Code)

API REST corporativa em Spring Boot para gerenciar eventos, participantes, categorias, lista de espera, indicadores administrativos e autenticação segura com JWT em cookie HttpOnly.
O front-end Angular institucional que consome esta API fica no repositório `eventos-Front`.
Segue integralmente os padrões de Engenharia Corporativa da skill unificada **`codiub-design`** (`references/engineering.md`): isolamento em camadas, DTOs `*Input`/`*Output` + `*Assembler`, tratamento global `Problema`, RBAC, JWT em cookie `HttpOnly` (`SameSite=Strict`), mascaramento LGPD, rate limit `HTTP 429`, migrations Flyway, testes automatizados e execução 100% nativa sem Docker.

---

## 1. Stack Tecnológica e Comandos do Terminal

- **Java 8** (`<java.version>8</java.version>`): **Restrição absoluta:** não use recursos de versões posteriores como `var`, `List.of`, `Optional.isEmpty`, records, text blocks nem switch expressions.
- **Spring Boot 2.7.18**, Spring Data JPA/Hibernate, Spring Security + JWT (jjwt), Flyway, MySQL, Lombok, ModelMapper, Apache POI (exportação Excel).
- **Namespaces:** Bean Validation (`javax.validation.*`), Persistência e Transações (`javax.persistence.*` e `javax.transaction.Transactional`). **Não** utilizar pacotes `jakarta.*`.

### Comandos Essenciais

```bash
# Compilar projeto
./mvnw -DskipTests compile            # Linux/macOS
.\mvnw.cmd -DskipTests compile        # Windows PowerShell

# Executar a aplicação (porta 8080)
./mvnw spring-boot:run                # Linux/macOS
.\mvnw.cmd spring-boot:run            # Windows PowerShell

# Executar bateria de testes automatizados
./mvnw test                           # Linux/macOS
.\mvnw.cmd test                       # Windows PowerShell

# Executar testes específicos
.\mvnw.cmd test "-Dtest=CrudEventoServiceTest,AuthControllerTest"
```

### Pré-requisitos de Execução Local
- MySQL ativo em `localhost:3306` (banco `Eventos`, criado automaticamente; usuário `root`, sem senha por padrão).
- Variável de ambiente `JWT_SECRET` com no mínimo 32 caracteres (HS256).

| Variável | Padrão Local | Finalidade |
|---|---|---|
| `JWT_SECRET` | (obrigatória) | Chave de assinatura criptográfica do JWT (mínimo 32 caracteres) |
| `JWT_EXPIRACAO_MINUTOS` | `60` | Tempo de expiração do token e do cookie |
| `JWT_COOKIE_SEGURO` | `false` | Flag `Secure` do cookie (`true` em produção HTTPS) |
| `CORS_ORIGENS` | `http://localhost:4200` | Origens web permitidas pelo CORS |
| `DB_URL` / `DB_USERNAME` / `DB_PASSWORD` | MySQL local, `root`, vazia | Conexão com o banco de dados |
| `ADMIN_USERNAME` / `ADMIN_SENHA` | `admin` / `123456` | Conta de administrador inicial criada pelo DataInitializer |
| `SHOW_SQL` | `false` | Habilita logs das queries SQL geradas pelo Hibernate |

---

## 2. Restrições Absolutas e Inegociáveis

1. **NUNCA USAR DOCKER:**
   - Este projeto não utiliza Docker, containers, Dockerfiles, docker-compose ou Nginx em container.
   - Não crie arquivos Docker nem sugira fluxos baseados em containerização. O banco roda em MySQL nativo/serviço local e a API via Maven Wrapper nativo.
2. **NÃO REALIZAR GIT PUSH DIRETO:**
   - Nunca realize `git push` sem que o usuário aprove e solicite explicitamente.
   - Trabalhe com commits atômicos e bem descritos em português.

---

## 3. Arquitetura em Camadas

```
com.eventos.eventos_api
├── controller/            # Endpoints REST (recebem input, delegam a service e retornam output)
├── domain/
│   ├── model/             # Entidades JPA e regras do domínio (Evento, Participante, ListaEspera, Categoria, Usuario)
│   ├── repository/        # Repositórios Spring Data JPA
│   ├── service/           # Regras de negócio, cálculos e transações (@Transactional)
│   └── exception/         # NegocioException (400) e EntidadeNaoEncontradaException (404)
├── model/input/           # DTOs de entrada (*Input) com Bean Validation
├── model/output/          # DTOs de saída (*Output)
├── assembler/             # Conversores Entity -> Output (*Assembler)
├── exceptionHandler/      # ApiExceptionHandler (@ControllerAdvice) padronizando respostas em Problema
└── config/                # CORS, ModelMapper, SecurityConfig, filtros JWT e inicializadores
```

---

## 4. Regras Arquiteturais e Padrões de Projeto

- **Isolamento de Entidades:**
  - **Nunca exponha entidades JPA diretamente nos controllers.**
  - Entrada exclusivamente via DTOs de entrada (`*Input`) e saída via DTOs de saída (`*Output`), convertidos por assemblers (`*Assembler`).
  - Categorias utilizam `CategoriaOutput` e `CategoriaAssembler`.
- **Regras de Negócio no Service:**
  - Controllers não contêm regras de negócio nem lógica de persistência.
  - Métodos de escrita levam `@Transactional`.
- **Injeção de Dependências:**
  - Por construtor utilizando `@AllArgsConstructor` do Lombok.
  - **Atenção a dependências circulares:** `ParticipanteService` e `CrudEventoService` usam `ListaEsperaService`. Portanto, `ListaEsperaService` consome repositories diretamente e não deve injetar `CrudEventoService` nem `ParticipanteService`.
- **Tratamento de Exceções Corporativo:**
  - Erros de regra de negócio: `throw new NegocioException("mensagem")` → HTTP 400.
  - Recurso não localizado: `EntidadeNaoEncontradaException` → HTTP 404.
  - Propriedade de ordenação inválida: `PropertyReferenceException` tratada no `ApiExceptionHandler` → HTTP 400.
  - O corpo da resposta segue o modelo `Problema` (`status`, `dataHora`, `titulo`, `campos`). As mensagens devem ser claras e em português para exibição direta no front.
- **Paginação:**
  - Endpoints de listagem utilizam `Pageable` e devolvem `Page<*Output>` ordenados.
- **Banco de Dados (Flyway):**
  - Migrações em `src/main/resources/db/migration`, nomeadas `V0NN__descricao-com-hifens.sql`.
  - **Nunca modifique uma migration já executada.** Alterações de schema exigem uma nova migration sequencial.
  - O schema é controlado exclusivamente pelo Flyway (`ddl-auto` nunca cria tabelas).

---

## 5. Matriz de Segurança e Controle de Acesso (RBAC)

| Rota | Método | Acesso | Descrição |
|---|---|---|---|
| `/auth/login` | POST | Público | Autenticação e emissão de cookie HttpOnly `eventos_token` |
| `/auth/logout` | POST | Público | Encerramento de sessão e limpeza do cookie |
| `/auth/cadastro` | POST | Público | Cadastro de novo usuário cidadão (papel `USER`) |
| `/auth/me` | GET | Autenticado | Dados do usuário logado (`username`, `role`) |
| `/auth/alterar-senha` | PUT | Autenticado | Alteração de senha do próprio usuário logado |
| `/categorias` | GET | Público | Lista de categorias (`CategoriaOutput`) |
| `/eventos` | GET | Público | Listagem paginada de eventos públicos |
| `/eventos/{id}` | GET | Público | Detalhes de um evento específico |
| `/eventos` | POST | Autenticado | Criação de evento |
| `/eventos/{id}` | PUT | `ADMIN` | Edição completa de evento |
| `/eventos/{id}` | DELETE | `ADMIN` | Exclusão de evento (permitida apenas sem participantes) |
| `/eventos/indicadores` | GET | `ADMIN` | Indicadores e métricas de eventos para o CMS |
| `/eventos/excel` | GET | `ADMIN` | Relatório consolidado em planilha Excel (.xlsx) |
| `/participantes/evento/{id}` | GET | Autenticado | Participantes do evento (emails mascarados para `USER`) |
| `/participantes/quantidade/{id}`| GET | Autenticado | Quantidade de participantes inscritos |
| `/participantes` | GET | `ADMIN` | Listagem geral de participantes |
| `/participantes/{id}` | GET | `ADMIN` | Detalhes de participante |
| `/participantes/excel` | GET | `ADMIN` | Relatório Excel dos participantes de um evento |
| `/participantes` | POST | Autenticado | Inscrição em evento aberto |
| `/participantes/{id}` | DELETE | `ADMIN` | Cancelamento/remoção de participante |
| `/lista-espera/**` | GET | Autenticado | Consulta de lista de espera (emails mascarados para `USER`) |
| `/lista-espera` | POST | Autenticado | Inscrição em lista de espera (evento lotado) |
| `/lista-espera/{id}` | DELETE | `ADMIN` | Remoção manual de pessoa da fila |
| Qualquer outra rota | Qualquer | Autenticado | Bloqueio defensivo padrão |

---

## 6. Autenticação e Segurança Defensiva

- **Token em Cookie HttpOnly:**
  - O login grava o JWT no cookie `eventos_token` (`HttpOnly`, `SameSite=Strict`, `Path=/`, `Secure` configurável). O corpo da resposta nunca expõe o token.
  - O `JwtAuthFilter` autentica via cookie e aceita header `Authorization: Bearer` como alternativa.
- **Proteção contra Força Bruta:**
  - O `LoginTentativaService` bloqueia tentativas por 15 minutos (HTTP 429) após 5 falhas consecutivas de senha para o mesmo usuário e IP.
- **Mascaramento de Dados Pessoais (LGPD):**
  - Usuários com papel `USER` recebem emails de terceiros mascarados (`Privacidade.mascararEmail`).

---

## 7. Padrão de Commits e Testes Automatizados

- **Suíte de Testes (8 testes unitários):** `CrudEventoServiceTest` (5 testes cobrindo indicadores filtrados por categoria/período, período invertido, exportação `.xlsx` com `colunasOcultas`, lista vazia e filtros) e `AuthControllerTest` (3 testes cobrindo alteração de senha, senha atual incorreta e senha repetida), usando `src/test/resources/application.properties` isolado.
- Mensagens em **português (pt-BR)** no padrão Conventional Commits:
- `feat:` Nova funcionalidade ou endpoint
- `fix:` Correção de bug ou regra de negócio
- `refactor:` Mudança estrutural sem alteração de contrato
- `test:` Testes unitários ou de integração
- `docs:` Alterações em documentação (`README.md`, `CLAUDE.md`, `GEMINI.md`)
- `chore:` Dependências, Flyway ou configurações
