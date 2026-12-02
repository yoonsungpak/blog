from datetime import datetime

from sqlalchemy import BigInteger, Boolean, ForeignKey, String, TIMESTAMP, UniqueConstraint, text
from sqlalchemy.orm import Mapped, mapped_column

from models.BaseModel import BaseModel, IdentityType


class Board(BaseModel):
    __tablename__ = "boards"
    __table_args__ = (UniqueConstraint("url", name="uk_board_url"),)

    id: Mapped[int] = mapped_column(IdentityType, primary_key=True)
    url: Mapped[str | None] = mapped_column(String(255))
    name: Mapped[str | None] = mapped_column(String(255))
    is_public: Mapped[bool] = mapped_column(Boolean())
    display_order: Mapped[int] = mapped_column(BigInteger(), server_default=text("0"))
    category_id: Mapped[int | None] = mapped_column(
        BigInteger(), ForeignKey("categories.id", name="fk_boards_category", ondelete="SET NULL")
    )
    created_by: Mapped[str | None] = mapped_column(String(255))
    created_at: Mapped[datetime | None] = mapped_column(TIMESTAMP(timezone=True))
    updated_at: Mapped[datetime | None] = mapped_column(TIMESTAMP(timezone=True))
