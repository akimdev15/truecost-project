-- Tolled facilities inside the coverage rectangles whose tolls are not seeded. A route that crosses
-- one is refused, because pricing it as free would understate the trip and bias the toll decision.
-- Loaded from data/seeds/unpriced_facilities.csv by the seed loader.

create table unpriced_facility (
    id        bigint generated always as identity primary key,
    code      text not null unique,
    name      text not null,
    operator  text not null,
    latitude  numeric(9,6) not null check (latitude between -90 and 90),
    longitude numeric(9,6) not null check (longitude between -180 and 180)
);
