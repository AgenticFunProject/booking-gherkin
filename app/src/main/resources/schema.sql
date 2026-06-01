create table if not exists bookings (
    id bigint primary key,
    customer_id bigint not null,
    schedule_id bigint not null,
    quote_id bigint not null,
    customer_name varchar(255) not null,
    customer_email varchar(255) not null,
    customer_phone varchar(255),
    cargo_description varchar(1024) not null,
    cargo_weight_kg numeric(19, 2) not null,
    equipment_json text not null,
    status varchar(32) not null,
    booking_reference varchar(32) not null unique,
    created_at_epoch_millis bigint not null,
    updated_at_epoch_millis bigint not null
);

create index if not exists idx_bookings_customer_status_created
    on bookings (customer_id, status, created_at_epoch_millis desc, id desc);

create index if not exists idx_bookings_status_created
    on bookings (status, created_at_epoch_millis desc, id desc);
