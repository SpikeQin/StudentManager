# 蚀山教务管理系统 · StudentManager

蚀山教务管理系统用于管理学生档案、选课和成绩。管理员按学期开班，学生在线选退课，任课教师给自己负责的教学班录分。教师还可以从蚀山在线判题系统（SSOJ）导入竞赛成绩。学生登录后可以查看各科成绩并下载中文 PDF 成绩单。

**技术栈**　Java 21 · Jakarta Servlet · JSP · JDBC · MySQL 8 · HikariCP · Apache POI

## 界面与角色

教务系统与 SSOJ 使用相同的品牌标识、顶部导航和状态颜色。登录后点击左上角的「蚀」字标识即可返回当前角色的首页。手机上，宽表按记录分组显示，字段名和编辑操作始终可见。

| 角色 | 进入系统后 |
| --- | --- |
| 学生 | 查看各科成绩、平均分和学籍信息，在「选课与成绩」中筛选已选教学班。 |
| 教师 | 通过学号或姓名检索学生，在表格中编辑资料和成绩，打开「统计看板」比较各科分数段。 |
| 管理员 | 查看操作日志，管理教师账号，在「课程与教学班」中新增课程、分配教师和名额。 |

各页面复用[角色导航](src/main/webapp/WEB-INF/header.jspf)和[基础样式](src/main/webapp/resources/css/default.css)。交互使用原生 JavaScript 和 HTML 对话框，无需单独构建前端。

## 体验并发选课与教师授权

1. 管理员创建课程，指定学期、任课教师和容量。
2. 学生选课或退课。同一学期同一门课只能选择一个教学班，已有成绩后无法退课。
3. 教师在本人的教学班名单录分，学生查看自己的分数。课程操作与审计日志在同一事务中提交。

任课教师也可[从 SSOJ 导入个人 OI 赛成绩](docs/选课与课程成绩.md#从-ssoj-导入成绩)。上传 JSON 后先核对学号、原始得分和换算后的百分制成绩，确认时只填写空白成绩，已录的 0 分也会保留。可用[演示文件](docs/examples/oi-grades.json)试跑。

在独立的 MySQL 8.0.43 实例中，用 20 名模拟学生同时申请 3 个名额，最终 3 人选中、17 人收到冲突提示。测试还验证了教师归属、0 分、退课以及旧成绩保留。[操作步骤与并发控制](docs/选课与课程成绩.md) · [MySQL 测试](src/test/mysql/CourseMySqlSmoke.java)

## 体验原有四科成绩与报表

1. **教师录入。** 使用教师账号进入成绩管理，按学号定位学生，填写数据结构、操作系统、计算机网络或计算机组成原理的成绩。服务端校验非空分数为 0 到 100 的整数，保存后记录操作人与学号。[保存逻辑](src/main/java/servlet/update_score.java)
2. **核对分布。** 打开统计看板，查看该科的有效成绩数、平均分、及格率和五个分数段。空白或无效分数跳过，0 分计入统计。全科无人录入时显示“暂无有效成绩”。教师也可以下载带数值成绩的 Excel 工作簿。[统计逻辑](src/main/java/servlet/score_statistics.java) · [表格导出](src/main/java/servlet/ScoreExportServlet.java)
3. **学生取单。** 登录学生账号，点击 PDF 下载成绩单。服务器使用会话中的学号查询最新档案和成绩，下载链接中不含个人信息或分数。[成绩单实现](src/main/java/servlet/StudentReportServlet.java)

刚导入示例库时，可以用下面的数值核对看板。四科均有 7 条有效成绩；录入新分数后，只有对应科目的汇总应发生变化。

| 科目 | 平均分 | 最低分 | 最高分 | 90 分及以上人数 |
| --- | ---: | ---: | ---: | ---: |
| 数据结构 | 81.7 | 64 | 93 | 2 |
| 操作系统 | 80.9 | 68 | 93 | 1 |
| 计算机网络 | 81.4 | 68 | 95 | 2 |
| 计算机组成原理 | 83.9 | 76 | 92 | 1 |

## 实现细节

| 关注点 | 实现 |
| --- | --- |
| 学生建档 | 档案和空成绩在同一事务中创建。教师在建档成功页查看一次随机初始密码，请单独告知学生并提醒其修改。删除档案时由外键 `fk_score_student` 级联删除成绩。[建档逻辑](src/main/java/dao/StudentD.java) |
| 列表查询 | 学生列表支持学号精确匹配和姓名片段搜索，成绩列表一次联表查询获取姓名、专业和四科分数。两者都按学号分页，当前页数据只保留在本次请求中。[ScoreD](src/main/java/dao/ScoreD.java) |
| 会话与角色 | 学生、教师和管理员共用登录页。密码及验证码验证通过后更新会话 ID，按角色进入对应页面。“记住账号”仅用于预填登录名。[登录控制器](src/main/java/servlet/check_login.java) |
| 账号与审计 | 管理员维护教师账号、查询操作日志；密码使用带随机盐的 PBKDF2，旧格式在成功登录后升级。[密码处理](src/main/java/util/PasswordUtil.java) · [操作日志](src/main/java/util/LogUtil.java) |
| 数据模型 | 学生档案与成绩通过学号关联，教师表区分管理员与教师，公告及操作日志单独存储。[建表与示例数据](student_manager.sql) |

## 本地运行

准备 JDK 21、Maven、Tomcat 10.1+ 和 MySQL 8.0。以下步骤在仓库根目录执行。

1. **初始化独立的本地数据库。** 在仓库根目录运行 `mysql --default-character-set=utf8mb4 -u root -p`。全新示例库先执行 `SOURCE student_manager.sql`，再执行 `USE student_manager;` 和 `SOURCE sql/01_course_selection.sql`。**已有数据库请先备份，只执行一次增量脚本。** 基础脚本会重建数据表。[升级前检查](docs/选课与课程成绩.md)
2. **连接数据库。** 在启动 Tomcat 的环境中配置 `STUDENT_DB_URL`、`STUDENT_DB_USERNAME` 和 `STUDENT_DB_PASSWORD`。可参考 [db.properties.example](src/main/resources/db.properties.example)。也可在本机复制为 `db.properties`，但该文件会打入 WAR，分发构建物前请检查。[连接池与导出配置](docs/连接池与成绩导出.md)
3. **构建与启动。** 执行 `mvn clean package`，将 `target/student-manager.war` 放入 Tomcat 的 `webapps/` 目录并启动容器。[打开本地登录页](http://localhost:8080/student-manager/login.jsp)

| 本地示例账号 | 初始密码 | 可以体验的操作 |
| --- | --- | --- |
| `tea001` | `tea001` | 录入成绩、查看统计、导出成绩表 |
| `202412211214` | `202412211214` | 查询个人成绩、下载 PDF |
| `ztw` | `ztw` | 维护教师账号、核对操作日志 |

## 测试与部署

[GitHub Actions 验收记录](https://github.com/SpikeQin/StudentManager/actions/runs/49068060679) 覆盖 35 项自动化测试、WAR 打包、15 个 JSP 的 Jasper 编译和 MySQL 8 选课测试。测试使用临时数据库和合成学生，执行结束后不保留学生数据。

在仓库根目录执行 `mvn test`。当前测试集有 41 项，使用 H2 内存数据库和合成数据，无需配置 MySQL 或启动 Tomcat。覆盖建档回滚、分页筛选、操作日志页码边界、10,001 条成绩的统计与导出、个人成绩单权限，以及 OI 成绩匹配、批量写入和冲突回滚。[回归测试](src/test/java/servlet)

课程模块独立保存各学期的成绩，旧四科统计、PDF 和 Excel 仍读取原成绩表。系统使用 HikariCP 管理连接，MySQL 流式结果集配合 Apache POI SXSSF 逐行生成 `.xlsx`，保留学号前导零，分数可用于公式计算。[持续集成](.github/workflows/ci.yml) 另行编译 JSP 并在独立 MySQL 8 容器中验证选课。

原有的 `/teacher/score_excel.jsp` 和 `/student/pdf.jsp` 下载地址由 Servlet 处理。上传的头像保存在运行 Tomcat 的用户目录 `StudentManager/userImg/` 下，重新部署 WAR 后仍可使用。
