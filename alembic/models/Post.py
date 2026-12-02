from datetime import datetime

from sqlalchemy import BigInteger, ForeignKey, String, Text, TIMESTAMP, UniqueConstraint
from sqlalchemy.orm import Mapped, mapped_column

from models.BaseModel import BaseModel, IdentityType


class Post(BaseModel):
    __tablename__ = "posts"
    __table_args__ = (UniqueConstraint("cover_image_id", name="uk_post_cover_image_id"),)

    id: Mapped[int] = mapped_column(IdentityType, primary_key=True)
    author_id: Mapped[str | None] = mapped_column(String(255))
    board_id: Mapped[int] = mapped_column(
        BigInteger(), ForeignKey("boards.id", name="fk_board_id", ondelete="CASCADE")
    )
    title: Mapped[str] = mapped_column(String(255))
    content: Mapped[str] = mapped_column(Text())
    cover_image_id: Mapped[str | None] = mapped_column(
        String(255), ForeignKey("attachments.id", name="fk_post_cover_image", use_alter=True)
    )
    created_at: Mapped[datetime | None] = mapped_column(TIMESTAMP(timezone=True))
    updated_at: Mapped[datetime | None] = mapped_column(TIMESTAMP(timezone=True))
    deleted_at: Mapped[datetime | None] = mapped_column(TIMESTAMP(timezone=True))
