package dao;

import util.DBUtil;
import vo.Score;

import java.sql.*;
import java.util.ArrayList;
import java.util.function.Consumer;

/** 成绩查询、录入与报表。列表和导出使用相同的联表字段与学号顺序。 */
public class ScoreD {
    private static final String SCORE_COLUMNS = """
            s.id, s.data_structure, s.operating_system, s.computer_network, s.computer_organization
            """;
    private static final String WITH_STUDENT = "SELECT " + SCORE_COLUMNS + """
            , st.name AS student_name, st.major AS student_major
            FROM score s LEFT JOIN student st ON s.id = st.id
            """;

    public boolean updateScoreInfo(String id, String dataStructure, String operatingSystem,
                                   String computerNetwork, String computerOrganization) throws SQLException {
        String sql = "UPDATE score SET data_structure=?, operating_system=?, computer_network=?, computer_organization=? WHERE id=?";
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, dataStructure);
            ps.setString(2, operatingSystem);
            ps.setString(3, computerNetwork);
            ps.setString(4, computerOrganization);
            ps.setString(5, id);
            return ps.executeUpdate() == 1;
        }
    }

    public ArrayList<ScoreWithStudent> getOnePageWithStudent(int page, int size) throws SQLException {
        ArrayList<ScoreWithStudent> rows = new ArrayList<>();
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(WITH_STUDENT + "ORDER BY s.id LIMIT ?, ?")) {
            ps.setLong(1, (long) (page - 1) * size);
            ps.setInt(2, size);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) rows.add(buildScoreWithStudent(rs));
            }
        }
        return rows;
    }

    public ScoreWithStudent findWithIdWithStudent(String id) throws SQLException {
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(WITH_STUDENT + "WHERE s.id = ?")) {
            ps.setString(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? buildScoreWithStudent(rs) : null;
            }
        }
    }

    /** 统计只读取成绩列，不加载姓名和专业。 */
    public void forEachScore(Consumer<Score> consumer) throws SQLException {
        stream("SELECT " + SCORE_COLUMNS + "FROM score s", rs -> {
            Score score = new Score();
            readScore(rs, score);
            consumer.accept(score);
        });
    }

    public void forEachWithStudent(Consumer<ScoreWithStudent> consumer) throws SQLException {
        stream(WITH_STUDENT + "ORDER BY s.id", rs -> consumer.accept(buildScoreWithStudent(rs)));
    }

    @FunctionalInterface
    private interface RowHandler {
        void accept(ResultSet row) throws SQLException;
    }

    private void stream(String sql, RowHandler handler) throws SQLException {
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, ResultSet.TYPE_FORWARD_ONLY, ResultSet.CONCUR_READ_ONLY)) {
            // Connector/J 使用此特殊值开启流式结果集，避免驱动将全表缓存在堆中。
            if ("MySQL".equals(conn.getMetaData().getDatabaseProductName())) {
                ps.setFetchSize(Integer.MIN_VALUE);
            }
            try (ResultSet rows = ps.executeQuery()) {
                while (rows.next()) handler.accept(rows);
            }
        }
    }

    public int getScoreCount() throws SQLException {
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement("SELECT COUNT(*) FROM score");
             ResultSet rs = ps.executeQuery()) {
            rs.next();
            return rs.getInt(1);
        }
    }

    private static void readScore(ResultSet rs, Score score) throws SQLException {
        score.setId(rs.getString("id"));
        score.setDataStructure(rs.getString("data_structure"));
        score.setOperatingSystem(rs.getString("operating_system"));
        score.setComputerNetwork(rs.getString("computer_network"));
        score.setComputerOrganization(rs.getString("computer_organization"));
    }

    private static ScoreWithStudent buildScoreWithStudent(ResultSet rs) throws SQLException {
        ScoreWithStudent score = new ScoreWithStudent();
        readScore(rs, score);
        score.setStudentName(rs.getString("student_name"));
        score.setStudentMajor(rs.getString("student_major"));
        return score;
    }

    /**
     * 成绩联表视图 — 在 Score 基础上附加学生姓名、专业
     *
     * <p>由 LEFT JOIN 联表查询构建，调用方可通过 {@code getStudentName()} /
     * {@code getStudentMajor()} 直接获取学生信息，无需二次查询。
     */
    public static class ScoreWithStudent extends Score {
        private String studentName;
        private String studentMajor;

        public String getStudentName()     { return studentName; }
        public void setStudentName(String n) { this.studentName = n; }
        public String getStudentMajor()     { return studentMajor; }
        public void setStudentMajor(String m) { this.studentMajor = m; }
    }
}
