from datetime import datetime

from sqlalchemy import BigInteger, Boolean, ForeignKey, String, TIMESTAMP
from sqlalchemy.orm import Mapped, mapped_column

from models.BaseModel import BaseModel, IdentityType


class Comment(BaseModel):
    __tablename__ = "comments"

    id: Mapped[int] = mapped_column(IdentityType, primary_key=True)
    parent_id: Mapped[int | None] = mapped_column(
        BigInteger(), ForeignKey("comments.id", name="fk_parent_id", ondelete="CASCADE")
    )
    author_id: Mapped[str | None] = mapped_column(
        String(255), ForeignKey("users.id", name="fk_author_id", ondelete="SET NULL")
    )
    post_id: Mapped[int] = mapped_column(
        BigInteger(), ForeignKey("posts.id", name="fk_post_id", ondelete="CASCADE")
    )
    content: Mapped[str] = mapped_column(String(255))
    nickname: Mapped[str | None] = mapped_column(String(255))
    ip_prefix: Mapped[str | None] = mapped_column(String(255))
    password: Mapped[str | None] = mapped_column(String(255))
    is_post_author: Mapped[bool] = mapped_column(Boolean())
    created_at: Mapped[datetime] = mapped_column(TIMESTAMP(timezone=True))
    updated_at: Mapped[datetime | None] = mapped_column(TIMESTAMP(timezone=True))
    deleted_at: Mapped[datetime | None] = mapped_column(TIMESTAMP(timezone=True))
