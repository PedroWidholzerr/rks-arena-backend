-- V4: brasão do Time (cor do campo, cor da figura e figura do escudo). Tudo opcional: sem valor, a tela deriva do id.

ALTER TABLE "time" ADD COLUMN cor_campo varchar(7);
ALTER TABLE "time" ADD COLUMN cor_figura varchar(7);
ALTER TABLE "time" ADD COLUMN figura varchar(10);
ALTER TABLE "time" ADD CONSTRAINT ck_time_cor_campo CHECK (cor_campo IS NULL OR cor_campo ~ '^#[0-9a-f]{6}$');
ALTER TABLE "time" ADD CONSTRAINT ck_time_cor_figura CHECK (cor_figura IS NULL OR cor_figura ~ '^#[0-9a-f]{6}$');
ALTER TABLE "time" ADD CONSTRAINT ck_time_figura CHECK (figura IS NULL OR figura IN ('BANDA','ASNA','ONDAS','QUARTOS','ASPA','PALAS','CRUZ','LISA'));
