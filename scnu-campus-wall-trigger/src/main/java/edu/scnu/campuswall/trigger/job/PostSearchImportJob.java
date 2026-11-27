package edu.scnu.campuswall.trigger.job;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import edu.scnu.campuswall.domain.post.service.IPostSearchImportService;
import edu.scnu.campuswall.domain.post.model.valobj.PostSearchImportPageVO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/** 一次性非 Web 导入入口，检查点只保存主键与计数，不含正文。 */
@Component
@Profile("search-import")
public class PostSearchImportJob implements ApplicationRunner {
    private static final Logger LOGGER = LoggerFactory.getLogger(PostSearchImportJob.class);
    private static final Path CHECKPOINT = Path.of("log/es-search-cutover/import-progress.json");
    private final IPostSearchImportService service;
    private final String index;

    public PostSearchImportJob(IPostSearchImportService service,
                               @Value("${campus.elasticsearch.index}") String index) {
        this.service = service;
        this.index = index;
    }

    @Override
    public void run(ApplicationArguments arguments) throws IOException {
        Files.createDirectories(CHECKPOINT.getParent());
        JSONObject progress = load();
        String phase = arguments.containsOption("search-import.phase")
                ? arguments.getOptionValues("search-import.phase").get(0) : "full";
        if ("full".equals(phase)) {
            importAll(progress);
        } else if ("delta".equals(phase) && progress.getBooleanValue("fullCompleted")) {
            importChanges(progress);
        } else {
            throw new IllegalArgumentException("导入阶段无效或全量尚未完成");
        }
    }

    private JSONObject load() throws IOException {
        if (Files.exists(CHECKPOINT)) {
            JSONObject progress = JSON.parseObject(Files.readString(CHECKPOINT, StandardCharsets.UTF_8));
            if (!index.equals(progress.getString("index"))) {
                throw new IllegalStateException("检查点目标索引不一致");
            }
            return progress;
        }
        JSONObject progress = new JSONObject();
        progress.put("index", index);
        progress.put("startTaskId", service.lastTaskId());
        progress.put("upperId", service.upperBound());
        progress.put("count", 0L);
        save(progress);
        return progress;
    }

    private void importAll(JSONObject progress) throws IOException {
        while (!progress.getBooleanValue("fullCompleted")) {
            PostSearchImportPageVO page =
                    service.importPage(progress.getString("lastId"), progress.getString("upperId"));
            progress.put("lastId", page.lastPostId());
            long count = progress.getLongValue("count") + page.count();
            progress.put("count", count);
            progress.put("fullCompleted", page.count() == 0);
            save(progress);
            if (LOGGER.isInfoEnabled() && (count % 10000 == 0 || page.count() == 0)) {
                LOGGER.info("POST_SEARCH_IMPORT index={}, count={}, completed={}", index, count, page.count() == 0);
            }
        }
    }

    private void importChanges(JSONObject progress) throws IOException {
        // 每次补齐从初始边界重读，避免前次运行时尚未提交的低位任务被游标跳过。
        Long afterId = progress.getLong("startTaskId");
        int count = 0;
        while (true) {
            PostSearchImportPageVO page = service.importChanges(afterId);
            count += page.count();
            afterId = page.lastTaskId();
            if (page.count() == 0) {
                break;
            }
        }
        progress.put("lastDeltaTaskId", afterId);
        progress.put("deltaCount", count);
        save(progress);
        if (LOGGER.isInfoEnabled()) {
            LOGGER.info("POST_SEARCH_DELTA index={}, count={}", index, count);
        }
    }

    private void save(JSONObject progress) throws IOException {
        Path temporary = CHECKPOINT.resolveSibling("import-progress.tmp");
        Files.writeString(temporary, progress.toJSONString(), StandardCharsets.UTF_8);
        Files.move(temporary, CHECKPOINT, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
    }
}
