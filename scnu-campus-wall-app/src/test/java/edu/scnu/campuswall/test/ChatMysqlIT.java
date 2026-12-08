package edu.scnu.campuswall.test;
import edu.scnu.campuswall.infrastructure.adapter.repository.MysqlChatRepository;
import edu.scnu.campuswall.infrastructure.dao.IChatDao;
import edu.scnu.campuswall.infrastructure.dao.IProfileDao;
import edu.scnu.campuswall.infrastructure.dao.po.CampusUserPO;
import edu.scnu.campuswall.domain.chat.service.impl.ChatServiceImpl;
import edu.scnu.campuswall.domain.chat.model.entity.ChatMessageEntity;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.session.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.YamlPropertiesFactoryBean;
import org.springframework.core.io.ClassPathResource;
import java.io.InputStream;
import java.nio.file.*;
import java.sql.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
/** 仅显式运行，所有 DDL/DML 限于当前连接临时表，不修改项目表。 */
class ChatMysqlIT {
 @Test void executesRealMapperAgainstSessionTemporaryTables() throws Exception {
  YamlPropertiesFactoryBean yaml=new YamlPropertiesFactoryBean();yaml.setResources(new ClassPathResource("application-local.yml"));
  Properties properties=yaml.getObject();
  org.springframework.core.env.StandardEnvironment environment=new org.springframework.core.env.StandardEnvironment();
  environment.getPropertySources().addLast(new org.springframework.core.env.PropertiesPropertySource("local-test",properties));
  Path root=Path.of(System.getProperty("user.dir")).getParent();
  Path dotenv=root.resolve(".env");
  if(Files.exists(dotenv)) {
   Properties local=new Properties();
   try(java.io.Reader reader=Files.newBufferedReader(dotenv)) {local.load(reader);}
   environment.getPropertySources().addLast(new org.springframework.core.env.PropertiesPropertySource("local-dotenv",local));
  }
  String url=environment.getProperty("spring.datasource.url");
  assertTrue(url!=null && (url.startsWith("jdbc:mysql://127.0.0.1:")||url.startsWith("jdbc:mysql://localhost:")),"仅允许本机数据库");
  Connection opened;
  try {opened=DriverManager.getConnection(url,environment.getProperty("spring.datasource.username"),environment.getProperty("spring.datasource.password"));}
  catch(SQLException exception) {throw new AssertionError("本机MySQL不可用；SQLState="+exception.getSQLState()+"，错误码="+exception.getErrorCode());}
  try(Connection connection=opened) {
   String migration=Files.readString(root.resolve("docs/database/migrations/2026-12-07-chat.sql"));
   try(Statement statement=connection.createStatement()) {
    for(String ddl:migration.replace("CREATE TABLE IF NOT EXISTS","CREATE TEMPORARY TABLE").split(";")) if(!ddl.isBlank()) statement.execute(ddl);
   }
   connection.setAutoCommit(false);
   Configuration config=new Configuration();
   config.setEnvironment(new org.apache.ibatis.mapping.Environment("chat-temporary",
    new org.apache.ibatis.transaction.jdbc.JdbcTransactionFactory(),
    new org.apache.ibatis.datasource.unpooled.UnpooledDataSource()));
   try(InputStream input=getClass().getClassLoader().getResourceAsStream("mybatis/mapper/ChatMapper.xml")) {
    new XMLMapperBuilder(input,config,"ChatMapper.xml",config.getSqlFragments()).parse();
   }
   try(SqlSession session=new SqlSessionFactoryBuilder().build(config).openSession(connection)) {
    IProfileDao profiles=mock(IProfileDao.class);
    when(profiles.getUserIdByCode("a")).thenReturn("ua");when(profiles.getUserIdByCode("b")).thenReturn("ub");
    CampusUserPO a=new CampusUserPO();a.setId("ua");a.setUserCode("a");
    CampusUserPO b=new CampusUserPO();b.setId("ub");b.setUserCode("b");
    when(profiles.listUsersByIds(anyList())).thenReturn(List.of(a,b));
    MysqlChatRepository repository=new MysqlChatRepository(session.getMapper(IChatDao.class),profiles);
    ChatServiceImpl chats=new ChatServiceImpl(repository);
    String id=chats.create("a","b").id();
    assertEquals(id,chats.create("b","a").id());
    assertNull(chats.summary(id,"a").latest());
    assertEquals(0L,chats.unreadCount("a"));
    String retry=UUID.randomUUID().toString();
    ChatMessageEntity first=chats.send(id,"a",retry,"你好");
    assertEquals(first,chats.send(id,"a",retry,"你好"));
    chats.send(id,"b",UUID.randomUUID().toString(),"回复");
    session.commit();
    assertEquals(1L,chats.summary(id,"b").unread());
    assertEquals(1L,chats.unreadCount("b"));
    assertEquals(1L,chats.unreadCount("a"));
    assertEquals("回复",chats.summary(id,"a").latest().content());
    assertEquals(first.id(),chats.messages(id,"a",2L,null,1).items().get(0).id());
    assertTrue(chats.messages(id,"a",null,0L,1).hasMore());
    chats.read(id,"b",1L);assertEquals(0L,chats.summary(id,"b").unread());
    assertEquals(0L,chats.unreadCount("b"));session.commit();
    chats.send(id,"a",UUID.randomUUID().toString(),"回滚");session.rollback();
    assertEquals(2L,chats.get(id,"a",false).lastSeq());
    assertEquals(2,chats.messages(id,"a",null,null,30).items().size());
   }
  }
 }
}
