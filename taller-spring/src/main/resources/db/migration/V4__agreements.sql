-- Customers with a discount, in percent
create table agreements (
    customer text primary key,
    discount int not null check (discount between 1 and 50)
);
