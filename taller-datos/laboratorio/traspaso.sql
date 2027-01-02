\set maquina random(1, 3)
\set de random(1, 2)
select traspasar('M00' || :maquina, :de, 3 - :de, 1);
