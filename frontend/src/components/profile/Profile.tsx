import Image from "next/image";
import { getSiteSettings } from "@/lib/site-settings/siteSettings";
import styles from "./Profile.module.css";

export default async function Profile() {
    const { profileName, profileBio, profileImage } = await getSiteSettings();
    if (!profileName && !profileBio && !profileImage) return null;

    return (
        <section className={`${styles.profile} d-flex align-items-center gap-3`} aria-label="프로필">
            {profileImage ? (
                <Image className={`${styles.avatar} ${styles.avatarImage}`} src={profileImage}
                    alt={profileName ? `${profileName}의 프로필 사진` : "프로필 사진"}
                    width={64} height={64} unoptimized />
            ) : profileName && <div className={styles.avatar} aria-hidden="true">{[...profileName][0]}</div>}
            <div>
                {profileName && <p className={styles.profileName}>{profileName}</p>}
                {profileBio && <p className={styles.profileBio}>{profileBio}</p>}
            </div>
        </section>
    );
}
