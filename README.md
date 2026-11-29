# StudentManager · 教务成绩管理系统

StudentManager 用于管理学生档案和成绩。教师录入分数后，可以立即查看各科的成绩分布；学生登录自己的账号即可查询成绩并下载中文 PDF 成绩单。项目独立开发，使用 Java 21、Jakarta Servlet、JSP、JDBC 和 MySQL。

![StudentManager 的统一登录入口](docs/screenshots/login.png)

## 走完一次成绩录入

1. **教师录入。** 使用教师账号进入成绩管理，按学号定位学生，填写数据结构、操作系统、计算机网络或计算机组成原理的成绩。服务端校验非空分数为 0 到 100 的整数，保存后记录操作人与学号。[保存逻辑](src/main/java/servlet/update_score.java)
2. **核对分布。** 打开统计看板，查看该科的有效成绩数、平均分、及格率和五个分数段。空分数不计入该科的统计，数值 0 计入。教师也可以下载可在 Excel 中打开的成绩表。[统计逻辑](src/main/java/servlet/score_statistics.java) · [表格导出](src/main/webapp/teacher/score_excel.jsp)
3. **学生取单。** 使用对应的学生账号查看四科成绩，点击 PDF 下载成绩单。PDF 生成时加载项目附带的中文字体。[成绩单实现](src/main/webapp/student/pdf.jsp)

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
| 列表查询 | DAO 使用参数化 `LEFT JOIN`，一次分页查询返回学生姓名、专业和四科成绩，页面无需逐行再查学生表。[ScoreD](src/main/java/dao/ScoreD.java) |
| 会话与角色 | 学生、教师和管理员共用登录页。密码及验证码验证通过后更新会话 ID，按角色进入对应页面。“记住账号”仅用于预填登录名。[登录控制器](src/main/java/servlet/check_login.java) |
| 账号与审计 | 管理员维护教师账号、查询操作日志；密码使用带随机盐的 PBKDF2，旧格式在成功登录后升级。[密码处理](src/main/java/util/PasswordUtil.java) · [操作日志](src/main/java/util/LogUtil.java) |
| 数据模型 | 学生档案与成绩通过学号关联，教师表区分管理员与教师，公告及操作日志单独存储。[建表与示例数据](student_manager.sql) |

## 本地运行

准备 JDK 21、Maven、Tomcat 10.1+ 和 MySQL 8.0。以下步骤在仓库根目录执行。

1. **初始化独立的本地数据库。** 运行 `mysql --default-character-set=utf8mb4 -u root -p`，在 MySQL 命令行执行 `SOURCE student_manager.sql`。脚本会重建 `student_manager` 中的业务表并写入示例数据。
2. **连接数据库。** 复制 [db.properties.example](src/main/resources/db.properties.example)，将副本命名为同目录下的 `db.properties`，填写地址、账号和密码。Maven 会将该文件打入 WAR，分发构建物时请使用目标环境的配置。
3. **构建与启动。** 执行 `mvn clean package`，将 `target/student-manager.war` 放入 Tomcat 的 `webapps/` 目录并启动容器。[打开本地登录页](http://localhost:8080/student-manager/login.jsp)

| 本地示例账号 | 初始密码 | 可以体验的操作 |
| --- | --- | --- |
| `tea001` | `tea001` | 录入成绩、查看统计、导出成绩表 |
| `202412211214` | `202412211214` | 查询个人成绩、下载 PDF |
| `ztw` | `ztw` | 维护教师账号、核对操作日志 |

## 数据与部署范围

成绩模型固定为四科，当前统计与表格导出每次最多读取 10,000 条成绩记录。统计看板适合在此范围内核对全体学生的分布。表格导出采用 Excel 可读取的 HTML 表格格式。上传的头像存放在运行 Tomcat 的用户目录 `StudentManager/userImg/` 下，重新部署 WAR 后仍可使用。
