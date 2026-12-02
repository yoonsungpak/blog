from sqlalchemy import BigInteger, Integer
from sqlalchemy.orm import DeclarativeBase


class BaseModel(DeclarativeBase):
    pass


# SQLite needs exactly INTEGER for an automatically assigned rowid.
IdentityType = BigInteger().with_variant(Integer(), "sqlite")
