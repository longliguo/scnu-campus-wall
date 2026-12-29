package edu.scnu.campuswall.infrastructure.adapter.repository;

import edu.scnu.campuswall.domain.assistant.adapter.repository.IAssistantRepository;
import edu.scnu.campuswall.domain.assistant.model.valobj.AssistantSettingsVO;
import edu.scnu.campuswall.domain.assistant.model.valobj.AssistantTurnVO;
import edu.scnu.campuswall.types.exception.BusinessException;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.*;
import java.util.regex.Pattern;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Repository;

/**
 * 单节点部署。文件名作为认证数据，避免不同用户的密文被互换。
 *
 * @author llg
 * @since 2026/12/16
 */
@Repository
public class FileAssistantRepository implements IAssistantRepository {
    private static final String SETTINGS_FILE = "settings";
    private static final String KEY_FILE = "assistant.key";
    private static final Pattern MASTER_KEY_PATTERN = Pattern.compile("[A-Za-z0-9+/]{43}=");
    private static final int KEY_BYTES = 32;
    private static final int NONCE_BYTES = 12;
    private static final int TAG_BITS = 128;
    private final Path folder;
    private final String master;
    private final SecureRandom random = new SecureRandom();

    public FileAssistantRepository(
            @Value("${campus.assistant.directory:${user.home}/.campus-wall/assistant}") String folder,
            @Value("${CAMPUS_ASSISTANT_MASTER_KEY:}") String master) {
        this.folder = Path.of(folder);
        this.master = master;
    }

    @Override
    public AssistantSettingsVO settings() {
        if (Files.notExists(folder.resolve(SETTINGS_FILE))) {
            return new AssistantSettingsVO(false, "", "");
        }
        try (DataInputStream input = read(SETTINGS_FILE)) {
            boolean enabled = input.readBoolean();
            String endpoint = input.readUTF();
            // 保留原文件布局，旧配置的模型和欢迎语不再使用。
            input.readUTF();
            input.readUTF();
            return new AssistantSettingsVO(enabled, endpoint, input.readUTF());
        } catch (IOException error) {
            throw BusinessException.invalid("无法读取助手配置");
        }
    }

    @Override
    public void save(AssistantSettingsVO value) {
        try (ByteArrayOutputStream bytes = new ByteArrayOutputStream();
             DataOutputStream out = new DataOutputStream(bytes)) {
            out.writeBoolean(value.enabled());
            out.writeUTF(value.endpoint());
            out.writeUTF("");
            out.writeUTF("");
            out.writeUTF(value.key());
            write(SETTINGS_FILE, bytes.toByteArray());
        } catch (IOException error) {
            throw BusinessException.invalid("无法保存助手配置");
        }
    }

    private String name(String user) {
        return UUID.nameUUIDFromBytes(user.getBytes(StandardCharsets.UTF_8)).toString();
    }

    @Override
    public List<AssistantTurnVO> history(String user) {
        String file = name(user);
        if (Files.notExists(folder.resolve(file))) {
            return List.of();
        }
        try (DataInputStream input = read(file)) {
            List<AssistantTurnVO> turns = new ArrayList<>(HISTORY_LIMIT);
            while (input.available() > 0) {
                turns.add(new AssistantTurnVO(input.readUTF(), input.readUTF(), input.readLong()));
            }
            return List.copyOf(turns);
        } catch (IOException error) {
            throw BusinessException.invalid("无法读取助手会话");
        }
    }

    @Override
    public void append(String user, AssistantTurnVO turn) {
        List<AssistantTurnVO> turns = new ArrayList<>(history(user));
        turns.add(turn);
        try (ByteArrayOutputStream bytes = new ByteArrayOutputStream();
             DataOutputStream out = new DataOutputStream(bytes)) {
            for (AssistantTurnVO item : turns.subList(Math.max(0, turns.size() - HISTORY_LIMIT), turns.size())) {
                out.writeUTF(item.question());
                out.writeUTF(item.answer());
                out.writeLong(item.time());
            }
            write(name(user), bytes.toByteArray());
        } catch (IOException error) {
            throw BusinessException.invalid("无法保存助手会话");
        }
    }

    private byte[] encryptionKey(boolean initializing) throws IOException {
        if (!master.isBlank()) {
            if (!MASTER_KEY_PATTERN.matcher(master).matches()) {
                throw BusinessException.invalid("服务端助手主密钥格式错误");
            }
            return Base64.getDecoder().decode(master);
        }
        Path path = folder.resolve(KEY_FILE);
        // 仅首次保存时生成，不能在旧数据缺少密钥时覆盖原有加密关系。
        if (initializing && Files.notExists(path) && Files.notExists(folder.resolve(SETTINGS_FILE))) {
            byte[] key = new byte[KEY_BYTES];
            random.nextBytes(key);
            if (Files.getFileStore(folder).supportsFileAttributeView("posix")) {
                Files.createFile(path, java.nio.file.attribute.PosixFilePermissions.asFileAttribute(
                        java.nio.file.attribute.PosixFilePermissions.fromString("rw-------")));
                Files.write(path, key);
            } else {
                Files.write(path, key, StandardOpenOption.CREATE_NEW);
            }
            return key;
        }
        if (Files.notExists(path)) {
            throw BusinessException.invalid("助手密钥缺失，请恢复原密钥");
        }
        byte[] key = Files.readAllBytes(path);
        if (key.length != KEY_BYTES) {
            throw BusinessException.invalid("助手密钥文件损坏，请恢复原密钥");
        }
        return key;
    }

    private Cipher cipher(String file, byte[] nonce, int mode) throws GeneralSecurityException, IOException {
        byte[] key = encryptionKey(mode == Cipher.ENCRYPT_MODE && SETTINGS_FILE.equals(file));
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(mode, new SecretKeySpec(key, "AES"), new GCMParameterSpec(TAG_BITS, nonce));
        cipher.updateAAD(file.getBytes(StandardCharsets.UTF_8));
        return cipher;
    }

    private DataInputStream read(String file) throws IOException {
        try (InputStream input = Files.newInputStream(folder.resolve(file))) {
            Cipher cipher = cipher(file, input.readNBytes(NONCE_BYTES), Cipher.DECRYPT_MODE);
            return new DataInputStream(new ByteArrayInputStream(cipher.doFinal(input.readAllBytes())));
        } catch (GeneralSecurityException error) {
            throw BusinessException.invalid("助手数据解密失败，请检查服务端配置");
        }
    }

    private void write(String file, byte[] data) throws IOException {
        byte[] nonce = new byte[NONCE_BYTES];
        random.nextBytes(nonce);
        Files.createDirectories(folder);
        Path temp = folder.resolve(file + ".tmp");
        try {
            byte[] encrypted = cipher(file, nonce, Cipher.ENCRYPT_MODE).doFinal(data);
            try (OutputStream out = Files.newOutputStream(temp)) {
                out.write(nonce);
                out.write(encrypted);
            }
            Files.move(temp, folder.resolve(file), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (GeneralSecurityException error) {
            throw BusinessException.invalid("助手数据加密失败");
        }
    }
}
