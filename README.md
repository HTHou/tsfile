# TsFile 编码 Page 与 lz4-java 回归实验

本分支只包含实验代码。上一次合成基准保存在 [203342e](https://github.com/HTHou/tsfile/tree/203342e0d87682ffa9a1e24507557adfedd9cae7)。对生产源码无修改。

## 复现

使用单独的空目录作为工作区。需要 Git、Bash、Python 3、curl、shasum、JDK 17 或 21。统计脚本需要 pandas 2.2+ 和 numpy。GitHub Actions 先用 JDK 17 在 [e801d986](https://github.com/apache/tsfile/commit/e801d98615fd084429af15120b2830776f411d11) 构建生产 JAR。可在本地执行以下命令。

```bash
git clone https://github.com/apache/tsfile.git source
(cd source && git checkout --detach e801d98615fd084429af15120b2830776f411d11 && ./mvnw -Pwith-java -pl java/tsfile -am package -DskipTests -Dmaven.test.skip=true -Dspotless.skip=true -Drat.skip=true -Dcheckstyle.skip=true -Denforcer.skip=true)
mkdir -p lib
cp source/java/common/target/common-2.6.0-SNAPSHOT.jar source/java/tsfile/target/tsfile-2.6.0-SNAPSHOT.jar lib/
bash setup.sh
bash matrix.sh local17
bash end.sh localend17
python3 matches.py
python3 collect.py local17 localend17
python3 tables.py
```

基准在当前目录生成 pages.bin、各版本覆盖类和 JMH 结果，请在干净工作区运行。每个输出目录单独命名。对 Actions 数据可将不同任务的下载根目录分别传给 collect.py。不要把多个任务放在同一物理机器上并发测试。matrix.sh 以外部独立 JVM 实现 fork，以便平衡版本顺序。每轮用相同随机种子洗牌参数顺序。可设 GROUPS_RUN=page、hash 或 variant 单独运行。

## 文件

- Pages.java 生成编码 Page、1.11.4 JNI 压缩块与固定 hash 参考值。Codec.java 做逐页校验和单线程 JMH 测量。End.java 计时完整文件写读。
- isolate.py 使用固定摘要的上游 ByteArrays.java 生成变体。本轮只加载 v4、v9、v10。v10 采用短距辅助方法，区别于旧实验。旧版 Bench.java、Cross.java、isolate.sh、loops.sh 和 run.sh 仅用于历史对照，不是本轮入口。
- collect.py 导出原始轮次和跨 fork 误差。tables.py 和 matches.py 生成汇总和匹配直方图。
- raw.csv 中 fac 为 N 原生、S 安全 Java、F 自动选择。ac/ad/ao 分别是数组压缩、固定块解压、自压块解压，bc/bd/bo 为 DirectByteBuffer 对应组。h32/h64 和 sql 为哈希测试。sizes.csv 的 direct 在 variant 中未测，用 0 占位。env.csv 和 impl.csv 记录实际环境与加载路径。
- 归档中的 JMH JSON 保留各次 rawData 和 JMH 的误差。跨进程标准差、标准误和 CV 见 summary.csv 和 end_summary.csv。end.csv 的 allocated 仅指主线程分配。时间列按列名区分纳秒和毫秒。

## 实测结果与复测

[中文报告](report/REPORT.md) 包含五个环境、主轮次与复测。report 目录保存原始 CSV 和误差。工作流文件记录当次运行方式，end、repeat、mac、tail 中的运行号指向本次编译工件，过期后请替换成自己的构建运行号。若无 macOS Actions 容量，可像本轮一样使用本机测试。

```bash
bash tail.sh tail-local17
python3 matches.py
OUT=extra python3 collect.py tail-local17
for f in extra/*.csv; do cp "$f" "report/tail-${f##*/}"; done
python3 tail_summary.py
```

补测会在临时替换并恢复 pages.bin 后留下带尾部输入的匹配分布。原始周期和带尾部周期分别见 report/matches.csv 和 report/tail-matches.csv。Check.java 为匹配复制的逐字节参考测试。JMH 版本组和复测的完整 JSON 另行打包。
