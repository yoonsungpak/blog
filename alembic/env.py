from logging.config import fileConfig
import os
import sys
from pathlib import Path

from sqlalchemy import create_engine, make_url, pool

from alembic import context

# Local model modules live beside this migration environment.
sys.path.insert(0, str(Path(__file__).resolve().parent))
from models import Attachment, Board, Category, Comment, Post, SiteSetting, User
from models.BaseModel import BaseModel

config = context.config
if config.config_file_name is not None:
    fileConfig(config.config_file_name)

url = make_url(os.environ.get("BLOG_MIGRATION_DATABASE_URL") or config.get_main_option("sqlalchemy.url"))

# Left by the former search implementation and the previous migration tool.
unmanaged_tables = {
    "atlas_schema_revisions",
    "post_search",
    "post_search_config",
    "post_search_content",
    "post_search_data",
    "post_search_docsize",
    "post_search_idx",
}


def include_name(name, type_, parent_names):
    return type_ != "table" or name not in unmanaged_tables


def configure(**kwargs):
    context.configure(
        target_metadata=BaseModel.metadata,
        include_name=include_name,
        render_as_batch=url.get_backend_name() == "sqlite",
        compare_server_default=True,
        autogenerate_plugins=["alembic.autogenerate.*", "alembic.ext.checkconstraint_byname"],
        **kwargs,
    )


def run_migrations_offline():
    configure(url=url, literal_binds=True, dialect_opts={"paramstyle": "named"})
    with context.begin_transaction():
        context.run_migrations()


def run_migrations_online():
    connectable = create_engine(url, poolclass=pool.NullPool)
    with connectable.connect() as connection:
        if connection.dialect.name == "sqlite":
            # Batch table recreation requires FK enforcement off on this connection.
            # Use an explicit transaction so failed DDL and revision updates roll back together.
            connection.exec_driver_sql("PRAGMA foreign_keys=OFF")
            connection.exec_driver_sql("BEGIN IMMEDIATE")
            configure(connection=connection, transactional_ddl=True)
            context.run_migrations()
            violations = connection.exec_driver_sql("PRAGMA foreign_key_check").fetchmany(10)
            if violations:
                raise RuntimeError(f"SQLite foreign-key violations: {violations}")
            connection.commit()
        else:
            configure(connection=connection)
            with context.begin_transaction():
                context.run_migrations()


if context.is_offline_mode():
    run_migrations_offline()
else:
    run_migrations_online()
