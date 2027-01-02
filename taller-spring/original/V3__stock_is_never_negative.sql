alter table parts add constraint parts_stock_ck check (stock >= 0);
