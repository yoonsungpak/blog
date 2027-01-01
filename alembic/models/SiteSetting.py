from sqlalchemy import Boolean, Integer, String, Text, text
from sqlalchemy.orm import Mapped, mapped_column

from models.BaseModel import BaseModel


class SiteSettings(BaseModel):
    __tablename__ = "site_settings"

    id: Mapped[int] = mapped_column(Integer(), primary_key=True, autoincrement=False)
    site_title: Mapped[str] = mapped_column(String(80))
    site_description: Mapped[str] = mapped_column(String(200))
    profile_name: Mapped[str] = mapped_column(String(80))
    profile_bio: Mapped[str] = mapped_column(String(1000))
    theme_color: Mapped[str] = mapped_column(String(7), server_default="#28533c")
    github_url: Mapped[str] = mapped_column(String(500), server_default=text("''"))
    favicon_image: Mapped[str | None] = mapped_column(Text())
    profile_image: Mapped[str | None] = mapped_column(Text())
    about_enabled: Mapped[bool] = mapped_column(Boolean(), server_default=text("0"))
    about_content: Mapped[str | None] = mapped_column(Text())
