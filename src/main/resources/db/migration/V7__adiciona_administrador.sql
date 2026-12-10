ALTER TABLE tb_usuarios DROP CONSTRAINT IF EXISTS tb_usuarios_papel_check;
ALTER TABLE tb_usuarios ADD CONSTRAINT tb_usuarios_papel_check
    CHECK (papel IN ('ADMIN', 'FUNCIONARIO', 'TECNICO'));
CREATE UNIQUE INDEX uk_usuarios_email_minusculo ON tb_usuarios (lower(email));
