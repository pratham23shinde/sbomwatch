create table services (
    id varchar(36) primary key,
    name varchar(60) not null unique,
    owner varchar(80) not null,
    tier varchar(16) not null,
    active_snapshot_id varchar(36),
    created_at timestamp with time zone not null
);

create table snapshots (
    id varchar(36) primary key,
    service_id varchar(36) not null,
    source_name varchar(120) not null,
    format varchar(32) not null,
    component_count integer not null,
    skipped_count integer not null,
    ingested_at timestamp with time zone not null
);
create index ix_snapshots_service on snapshots(service_id, ingested_at);

create table components (
    id varchar(36) primary key,
    snapshot_id varchar(36) not null,
    ecosystem varchar(16) not null,
    name varchar(214) not null,
    version varchar(64) not null,
    purl varchar(300) not null,
    constraint uq_component unique (snapshot_id, ecosystem, name, version)
);
create index ix_components_package on components(ecosystem, name);
create index ix_components_snapshot on components(snapshot_id);

create table exposures (
    id varchar(36) primary key,
    service_id varchar(36) not null,
    ecosystem varchar(16) not null,
    package_name varchar(214) not null,
    version varchar(64) not null,
    advisory_id varchar(32) not null,
    severity varchar(16) not null,
    fixed_version varchar(64),
    summary varchar(500) not null,
    reference_url varchar(300) not null,
    status varchar(16) not null,
    detected_at timestamp with time zone not null,
    resolved_at timestamp with time zone,
    decided_by varchar(60),
    decision_note varchar(280),
    decided_at timestamp with time zone,
    constraint uq_exposure unique (service_id, ecosystem, package_name, version, advisory_id)
);
create index ix_exposures_advisory on exposures(advisory_id);
create index ix_exposures_service_status on exposures(service_id, status);
