package dao;

import com.fasterxml.jackson.core.JsonFactory;
import com.fasterxml.jackson.core.StreamReadConstraints;
import com.fasterxml.jackson.core.StreamReadFeature;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import dao.CourseD.Member;
import dao.CourseD.Problem;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** 只读取 SSOJ 个人 OI 赛的成绩导出格式，学号始终保留为原始字符串。 */
public final class OiGrades {
    public static final int MAX_BYTES = 256 * 1024;
    private static final ObjectMapper JSON = new ObjectMapper(JsonFactory.builder()
            .streamReadConstraints(StreamReadConstraints.builder().maxNestingDepth(5)
                    .maxNumberLength(20).maxStringLength(512).build())
            .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION).build())
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);

    public record Row(String id, int score, int grade, Member student) {
        public boolean writable() { return student != null && student.grade() == null; }
    }

    private final long contestId;
    private final String title;
    private final int maxScore;
    private final Map<String, Integer> scores;

    private OiGrades(long contestId, String title, int maxScore, Map<String, Integer> scores) {
        this.contestId = contestId;
        this.title = title;
        this.maxScore = maxScore;
        this.scores = Collections.unmodifiableMap(scores);
    }

    public long contestId() { return contestId; }
    public String title() { return title; }
    public int maxScore() { return maxScore; }

    public static OiGrades read(InputStream in) throws IOException {
        byte[] bytes = in.readNBytes(MAX_BYTES + 1);
        if (bytes.length > MAX_BYTES) throw new Problem(413, "文件不能超过 256 KiB");
        JsonNode root;
        try {
            String text = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString();
            root = JSON.readTree(text.startsWith("\uFEFF") ? text.substring(1) : text);
        } catch (IOException e) {
            throw new Problem(400, "文件解析失败，请选择 SSOJ 导出的 UTF-8 JSON 文件");
        }
        if (root == null || !root.isObject() || root.size() != 4 || !root.path("contestId").isIntegralNumber()
                || !root.path("contestId").canConvertToLong() || root.path("contestId").longValue() < 1
                || !root.path("title").isTextual() || root.path("title").textValue().isBlank()
                || root.path("title").textValue().length() > 256 || !root.path("rows").isArray()) {
            throw new Problem(400, "缺少有效的竞赛编号、标题或成绩列表，请核对导出文件");
        }
        int max = integer(root.path("maxScore"));
        if (max <= 0 || max % 100 != 0) throw new Problem(400, "每题满分 100，竞赛总分须为 100 的正整数倍");
        JsonNode rows = root.path("rows");
        if (rows.isEmpty() || rows.size() > 1000) throw new Problem(400, "每次导入 1 到 1000 条成绩");
        Map<String, Integer> scores = new LinkedHashMap<>();
        int index = 0;
        for (JsonNode row : rows) {
            index++;
            String id = row.path("username").textValue();
            if (!row.isObject() || row.size() != 2 || id == null || id.isBlank() || !id.equals(id.strip())
                    || id.length() > 50 || id.chars().anyMatch(Character::isISOControl)) {
                throw new Problem(400, "第 " + index + " 行学号无效，请使用保留前导零的文本学号");
            }
            int score = integer(row.path("score"));
            if (score < 0 || score > max) throw new Problem(400, "第 " + index + " 行得分须为 0 到 " + max + " 的整数");
            if (scores.putIfAbsent(id, score) != null) throw new Problem(400, "第 " + index + " 行学号重复，请核对名单");
        }
        return new OiGrades(root.get("contestId").longValue(), root.get("title").textValue(), max, scores);
    }

    private static int integer(JsonNode value) {
        return value.isIntegralNumber() && value.canConvertToInt() ? value.intValue() : -1;
    }

    List<Row> match(List<Member> roster) {
        Map<String, Member> byId = new HashMap<>();
        for (Member member : roster) byId.put(member.id(), member);
        List<Row> rows = new ArrayList<>();
        scores.forEach((id, score) -> {
            int grade = (int) ((100L * score + maxScore / 2) / maxScore);
            rows.add(new Row(id, score, grade, byId.get(id)));
        });
        return List.copyOf(rows);
    }
}
