from datetime import datetime

from sqlalchemy import BigInteger, Boolean, ForeignKey, Index, String, Text, TIMESTAMP
from sqlalchemy.orm import Mapped, mapped_column

from models.BaseModel import BaseModel


class Attachment(BaseModel):
    __tablename__ = "attachments"
    __table_args__ = (Index("idx_attachment_post_id", "post_id"),)

    id: Mapped[str] = mapped_column(String(255), primary_key=True)
    storage_key: Mapped[str] = mapped_column(String(255))
    original_filename: Mapped[str] = mapped_column(Text())
    content_type: Mapped[str] = mapped_column(String(255))
    size_bytes: Mapped[int] = mapped_column(BigInteger())
    is_image: Mapped[bool] = mapped_column(Boolean())
    uploaded_by: Mapped[str | None] = mapped_column(String(255))
    post_id: Mapped[int | None] = mapped_column(
        BigInteger(), ForeignKey("posts.id", name="fk_attachment_post", ondelete="CASCADE")
    )
    created_at: Mapped[datetime] = mapped_column(TIMESTAMP(timezone=True))
