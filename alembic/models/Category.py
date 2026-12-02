from sqlalchemy import BigInteger, String, text
from sqlalchemy.orm import Mapped, mapped_column

from models.BaseModel import BaseModel, IdentityType


class Category(BaseModel):
    __tablename__ = "categories"

    id: Mapped[int] = mapped_column(IdentityType, primary_key=True)
    name: Mapped[str] = mapped_column(String(255))
    display_order: Mapped[int] = mapped_column(BigInteger(), server_default=text("0"))
