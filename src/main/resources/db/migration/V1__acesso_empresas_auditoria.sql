-- ---------------------------------------------------------------- acesso
create table usuario (
    id                bigint generated always as identity primary key,
    nome              varchar(120) not null,
    email             varchar(254) not null,
    senha_hash        varchar(100),
    perfil            varchar(20)  not null check (perfil in ('ADMINISTRADOR', 'COLABORADOR', 'CLIENTE')),
    ativo             boolean      not null default true,
    mfa_ativo         boolean      not null default false,
    mfa_segredo       varchar(200),
    mfa_ultimo_passo  bigint       not null default 0,
    falhas_login      integer      not null default 0,
    bloqueado_ate     timestamptz,
    -- Muda quando o acesso é revogado; sessões abertas com a versão antiga caem.
    versao_credencial integer      not null default 0,
    criado_em         timestamptz  not null,
    constraint uq_usuario_email unique (email),
    constraint ck_usuario_email_minusculo check (email = lower(email)),
    constraint ck_usuario_mfa_segredo check (not mfa_ativo or mfa_segredo is not null)
);

create table codigo_recuperacao (
    id          bigint generated always as identity primary key,
    usuario_id  bigint      not null references usuario (id),
    codigo_hash varchar(64)    not null,
    usado_em    timestamptz,
    constraint uq_codigo_recuperacao unique (usuario_id, codigo_hash)
);

-- Links de uso único: convite e redefinição de senha. Só o hash do token é guardado.
create table token_senha (
    id         bigint generated always as identity primary key,
    usuario_id bigint      not null references usuario (id),
    token_hash varchar(64)    not null unique,
    criado_em  timestamptz not null,
    expira_em  timestamptz not null,
    usado_em   timestamptz
);
create index ix_token_senha_usuario on token_senha (usuario_id);

-- -------------------------------------------------------------- empresas
create table setor (
    id   bigint generated always as identity primary key,
    nome varchar(60) not null unique
);
insert into setor (nome) values ('Fiscal'), ('DP'), ('Contábil'), ('Societário');

create table empresa (
    id           bigint generated always as identity primary key,
    cnpj         varchar(14)     not null unique,
    razao_social varchar(200) not null,
    regime       varchar(20)  not null
        check (regime in ('SIMPLES_NACIONAL', 'MEI', 'LUCRO_PRESUMIDO', 'LUCRO_REAL', 'IMUNE_ISENTA')),
    ativa        boolean      not null default true,
    criada_em    timestamptz  not null
);

create table empresa_setor (
    empresa_id bigint not null references empresa (id),
    setor_id   bigint not null references setor (id),
    primary key (empresa_id, setor_id)
);

-- Quem do escritório atende cada empresa, por setor contratado.
create table carteira (
    id             bigint generated always as identity primary key,
    colaborador_id bigint not null references usuario (id),
    empresa_id     bigint not null references empresa (id),
    setor_id       bigint not null references setor (id),
    constraint uq_carteira unique (colaborador_id, empresa_id, setor_id),
    constraint fk_carteira_setor_contratado
        foreign key (empresa_id, setor_id) references empresa_setor (empresa_id, setor_id)
);
create index ix_carteira_empresa on carteira (empresa_id);

-- Liga o login de cliente às empresas dele. O gestor vê todos os setores.
create table vinculo (
    id         bigint generated always as identity primary key,
    usuario_id bigint      not null references usuario (id),
    empresa_id bigint      not null references empresa (id),
    papel      varchar(10) not null check (papel in ('GESTOR', 'USUARIO')),
    constraint uq_vinculo unique (usuario_id, empresa_id)
);
create index ix_vinculo_empresa on vinculo (empresa_id);

create table vinculo_setor (
    vinculo_id bigint not null references vinculo (id) on delete cascade,
    setor_id   bigint not null references setor (id),
    primary key (vinculo_id, setor_id)
);

-- ------------------------------------------------------------- auditoria
-- Trilha só de inserção. Cada evento guarda o hash do anterior, então alterar
-- ou remover um evento do meio quebra a corrente e aparece na verificação.
create table evento_auditoria (
    id            bigint       primary key,
    ocorrido_em   timestamptz  not null,
    usuario_id    bigint       references usuario (id),
    empresa_id    bigint       references empresa (id),
    acao          varchar(40)  not null,
    entidade      varchar(40),
    entidade_id   bigint,
    detalhe       varchar(1000),
    ip            varchar(45),
    user_agent    varchar(255),
    hash_anterior varchar(64)     not null,
    hash          varchar(64)     not null
);
create index ix_evento_auditoria_usuario on evento_auditoria (usuario_id, id);
create index ix_evento_auditoria_empresa on evento_auditoria (empresa_id, id);
create index ix_evento_auditoria_ocorrido on evento_auditoria (ocorrido_em);

create sequence evento_auditoria_seq owned by evento_auditoria.id;

create function evento_auditoria_calcular_hash(e evento_auditoria) returns varchar(64)
    language sql immutable as $$
    select encode(sha256(convert_to(jsonb_build_array(
        e.id, (extract(epoch from e.ocorrido_em) * 1000000)::bigint, e.usuario_id, e.empresa_id, e.acao,
        e.entidade, e.entidade_id, e.detalhe, e.ip, e.user_agent, e.hash_anterior)::text, 'UTF8')), 'hex')
$$;

create function evento_auditoria_encadear() returns trigger
    language plpgsql as $$
begin
    -- Um evento por vez até o commit: a ordem dos ids é a ordem da corrente.
    perform pg_advisory_xact_lock(hashtext('evento_auditoria'));
    new.id := nextval('evento_auditoria_seq');
    new.ocorrido_em := clock_timestamp();
    new.hash_anterior := coalesce(
        (select hash from evento_auditoria order by id desc limit 1), repeat('0', 64));
    new.hash := evento_auditoria_calcular_hash(new);
    return new;
end
$$;

create trigger evento_auditoria_encadear before insert on evento_auditoria
    for each row execute function evento_auditoria_encadear();

create function evento_auditoria_imutavel() returns trigger
    language plpgsql as $$
begin
    raise exception 'A trilha de auditoria não pode ser alterada nem apagada';
end
$$;

create trigger evento_auditoria_imutavel before update or delete or truncate on evento_auditoria
    for each statement execute function evento_auditoria_imutavel();

-- Devolve o id do primeiro evento inconsistente, ou nulo se a corrente está íntegra.
create function evento_auditoria_primeira_quebra() returns bigint
    language sql stable as $$
    select id from (
        select e.id, e.hash, e.hash_anterior,
               evento_auditoria_calcular_hash(e) as recalculado,
               lag(e.hash, 1, repeat('0', 64)::varchar) over (order by e.id) as esperado
        from evento_auditoria e
    ) t
    where hash <> recalculado or hash_anterior <> esperado
    order by id
    limit 1
$$;
