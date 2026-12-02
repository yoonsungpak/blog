package ng.yoonsu.blog.config.persistence;

import java.sql.Types;
import org.hibernate.community.dialect.SQLiteDialect;

public class BlogSQLiteDialect extends SQLiteDialect {
    @Override
    public boolean equivalentTypes(int expected, int actual) {
        // SQLite reports rowid primary keys as INTEGER, which stores signed 64-bit values.
        return super.equivalentTypes(expected, actual)
                || (expected == Types.BIGINT && actual == Types.INTEGER);
    }
}
