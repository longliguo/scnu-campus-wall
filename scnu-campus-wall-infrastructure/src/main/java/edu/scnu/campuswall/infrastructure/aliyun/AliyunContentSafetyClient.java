package edu.scnu.campuswall.infrastructure.aliyun;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONArray;
import edu.scnu.campuswall.infrastructure.aliyun.dto.AliyunModerationResultDTO;
import com.alibaba.fastjson.JSONObject;
import com.alibaba.fastjson.JSONException;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.time.Clock;
import java.time.Duration;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** 原生HTTPS接入增强版；附件通过官方临时上传空间送审，不开放本地私有媒体。 */
@Component
public class AliyunContentSafetyClient {
 private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger(AliyunContentSafetyClient.class);
 private final HttpClient http;
 private final String id;
 private final String secret;
 private final URI endpoint;
 private final Clock clock;
 @Autowired
 public AliyunContentSafetyClient(@Qualifier("auditHttpClient") HttpClient http,
  @Value("${campus.audit.aliyun.access-key-id:}") String id,
  @Value("${campus.audit.aliyun.access-key-secret:}") String secret,
  @Value("${campus.audit.aliyun.region:cn-shanghai}") String region) {
  this(http,id,secret,region,Clock.systemUTC());
 }
 public AliyunContentSafetyClient(HttpClient http,String id,String secret,String region,Clock clock) {
  if(!List.of("cn-shanghai","cn-beijing","cn-hangzhou","cn-shenzhen","cn-chengdu").contains(region))
   throw new IllegalArgumentException("不支持的阿里内容审核地域");
  this.http=http;this.id=id;this.secret=secret;this.clock=clock;
  endpoint=URI.create("https://green-cip."+region+".aliyuncs.com/");
 }
 public AliyunModerationResultDTO checkText(String scene,String text) {
  if(text.isBlank()) return new AliyunModerationResultDTO("Pass", List.of());
  // 标准服务单次最多600字。长文不截断、不拆分丢失语境，转人工处理。
  if(text.length()>600) { LOG.warn("内容安全 action=TextModerationPlus result=UNAVAILABLE reason=TEXT_TOO_LONG"); return new AliyunModerationResultDTO("UNAVAILABLE", List.of()); }
  String service="PROFILE".equals(scene)?"nickname_detection_pro":"comment_detection_pro";
  try { return result(call("TextModerationPlus",Map.of("Service",service,"ServiceParameters",JSON.toJSONString(Map.of("content",text))))); }
  catch(InterruptedException failure){Thread.currentThread().interrupt();return new AliyunModerationResultDTO("UNAVAILABLE", List.of());}
  catch(IOException|JSONException failure){return new AliyunModerationResultDTO("UNAVAILABLE", List.of());}
 }
 public AliyunModerationResultDTO checkImage(byte[] bytes) {
  if(bytes.length==0||bytes.length>20*1024*1024) { LOG.warn("内容安全 action=ImageModeration result=UNAVAILABLE reason=INVALID_IMAGE_SIZE"); return new AliyunModerationResultDTO("UNAVAILABLE", List.of()); }
  try {
   JSONObject token=call("DescribeUploadToken",Map.of());
   if(token==null) return new AliyunModerationResultDTO("UNAVAILABLE", List.of());
   for(String field:List.of("AccessKeyId","AccessKeySecret","SecurityToken","OssInternetEndPoint","BucketName","FileNamePrefix"))
    if(!(token.get(field) instanceof String value)||value.isBlank()) { LOG.warn("内容安全 action=UPLOAD result=UNAVAILABLE reason=INVALID_TOKEN"); return new AliyunModerationResultDTO("UNAVAILABLE", List.of()); }
   String object=token.getString("FileNamePrefix")+UUID.randomUUID();
   if(!upload(token,object,bytes)) return new AliyunModerationResultDTO("UNAVAILABLE", List.of());
   return result(call("ImageModeration",Map.of("Service","baselineCheck","ServiceParameters",
    JSON.toJSONString(Map.of("ossBucketName",token.getString("BucketName"),"ossObjectName",object)))));
  } catch(InterruptedException failure){Thread.currentThread().interrupt();return new AliyunModerationResultDTO("UNAVAILABLE", List.of());}
  catch(IOException|JSONException failure){return new AliyunModerationResultDTO("UNAVAILABLE", List.of());}
 }
 private JSONObject call(String action,Map<String,String> input) throws IOException,InterruptedException {
  long started = System.nanoTime();
  if(id.isBlank()||secret.isBlank()) {
   LOG.warn("内容安全 action={} result=UNAVAILABLE reason=MISSING_CONFIGURATION", action);
   return null;
  }
  TreeMap<String,String> params=new TreeMap<String,String>(input);
  params.put("Action",action);params.put("Version","2022-03-02");params.put("Format","JSON");
  params.put("AccessKeyId",id);params.put("SignatureMethod","HMAC-SHA1");params.put("SignatureVersion","1.0");
  params.put("Timestamp",DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss'Z'").withZone(ZoneOffset.UTC).format(clock.instant()));
  params.put("SignatureNonce",UUID.randomUUID().toString());
  params.put("Signature",hmac(secret+"&","POST&%2F&"+encode(form(params))));
  HttpRequest request=HttpRequest.newBuilder(endpoint).timeout(Duration.ofSeconds(10))
   .header("Content-Type","application/x-www-form-urlencoded; charset=utf-8")
   .POST(HttpRequest.BodyPublishers.ofString(form(params))).build();
  try {
  HttpResponse<String> response=http.send(request,HttpResponse.BodyHandlers.ofString());
  if(response.statusCode()!=200) {
   LOG.warn("内容安全 action={} result=UNAVAILABLE reason=HTTP_STATUS httpStatus={} elapsedMs={}",
    action,response.statusCode(),(System.nanoTime()-started)/1_000_000);
   return null;
  }
  JSONObject root=JSON.parseObject(response.body());
  if(root==null||!(root.get("Code") instanceof Number code)||code.intValue()!=200||!(root.get("Data") instanceof JSONObject data)) {
   LOG.warn("内容安全 action={} result=UNAVAILABLE reason=INVALID_RESPONSE httpStatus=200 elapsedMs={}",
    action,(System.nanoTime()-started)/1_000_000);
   return null;
  }
  String result = "DescribeUploadToken".equals(action) ? "TOKEN_READY" : risk(data);
  if ("UNAVAILABLE".equals(result)) {
   LOG.warn("内容安全 action={} result=UNAVAILABLE reason=INVALID_RISK elapsedMs={}",action,(System.nanoTime()-started)/1_000_000);
  } else if (LOG.isInfoEnabled()) {
   LOG.info("内容安全 action={} result={} httpStatus=200 elapsedMs={}",action,result,(System.nanoTime()-started)/1_000_000);
  }
  return data;
  } catch (IOException | InterruptedException | JSONException failure) {
   // 不记录异常消息和响应，避免泄露审核原文及临时上传凭据。
   LOG.warn("内容安全 action={} result=UNAVAILABLE reason={} elapsedMs={}",
    action,failure.getClass().getSimpleName(),(System.nanoTime()-started)/1_000_000);
   throw failure;
  }
 }
 private boolean upload(JSONObject token,String object,byte[] bytes) throws IOException,InterruptedException {
  String address=token.getString("OssInternetEndPoint");
  URI oss;
  try {oss=URI.create(address.contains("://")?address:"https://"+address);}
  catch(IllegalArgumentException failure){return false;}
  if(oss.getHost()==null||!oss.getHost().endsWith(".aliyuncs.com")||oss.getUserInfo()!=null||oss.getPort()!=-1
   ||oss.getQuery()!=null||oss.getFragment()!=null||!(oss.getPath().isEmpty()||"/".equals(oss.getPath()))) return false;
  String bucket=token.getString("BucketName");
  if(!bucket.matches("[a-z0-9][a-z0-9-]{1,61}[a-z0-9]")||!object.matches("[a-zA-Z0-9/_.-]+")||object.contains("..")) return false;
  String date=DateTimeFormatter.ofPattern("EEE, dd MMM yyyy HH:mm:ss 'GMT'",Locale.US).withZone(ZoneOffset.UTC).format(clock.instant());
  String security=token.getString("SecurityToken");
  String signature=hmac(token.getString("AccessKeySecret"),"PUT\n\napplication/octet-stream\n"+date+"\nx-oss-security-token:"+security+"\n/"+bucket+"/"+object);
  HttpRequest request=HttpRequest.newBuilder(URI.create("https://"+bucket+"."+oss.getHost()+"/"+object))
   .timeout(Duration.ofSeconds(10)).header("Date",date).header("Content-Type","application/octet-stream")
   .header("x-oss-security-token",security).header("Authorization","OSS "+token.getString("AccessKeyId")+":"+signature)
   .PUT(HttpRequest.BodyPublishers.ofByteArray(bytes)).build();
  long started = System.nanoTime();
  try {
   int status = http.send(request,HttpResponse.BodyHandlers.discarding()).statusCode();
   if(status!=200) LOG.warn("内容安全 action=UPLOAD result=UNAVAILABLE httpStatus={} elapsedMs={}",status,(System.nanoTime()-started)/1_000_000);
   else if(LOG.isInfoEnabled()) LOG.info("内容安全 action=UPLOAD result=SUCCESS httpStatus=200 elapsedMs={}",(System.nanoTime()-started)/1_000_000);
   return status==200;
  } catch(IOException | InterruptedException failure) {
   LOG.warn("内容安全 action=UPLOAD result=UNAVAILABLE reason={} elapsedMs={}",failure.getClass().getSimpleName(),(System.nanoTime()-started)/1_000_000);
   throw failure;
  }
 }
 private static AliyunModerationResultDTO result(JSONObject data) {
  String suggestion = risk(data);
  if ("UNAVAILABLE".equals(suggestion) || "Pass".equals(suggestion))
   return new AliyunModerationResultDTO(suggestion, List.of());
  List<String> labels = new java.util.ArrayList<String>();
  if (data.get("Result") instanceof JSONArray results) {
   for (int index = 0; index < results.size(); index++) {
    if (results.get(index) instanceof JSONObject item && item.get("Label") instanceof String label && !label.isBlank())
     labels.add(label);
   }
  }
  return new AliyunModerationResultDTO(suggestion, labels);
 }
 private static String risk(JSONObject data) {
  if(data==null||!(data.get("RiskLevel") instanceof String level)) return "UNAVAILABLE";
  return switch(level){case "none"->"Pass";case "high"->"Block";case "medium","low"->"Review";default->"UNAVAILABLE";};
 }
 private static String encode(String value){return URLEncoder.encode(value,StandardCharsets.UTF_8).replace("+","%20").replace("*","%2A").replace("%7E","~");}
 private static String form(Map<String,String> values){return values.entrySet().stream().map((Map.Entry<String,String> entry)->encode(entry.getKey())+"="+encode(entry.getValue())).collect(java.util.stream.Collectors.joining("&"));}
 private static String hmac(String key,String text){
  try {Mac mac=Mac.getInstance("HmacSHA1");mac.init(new SecretKeySpec(key.getBytes(StandardCharsets.UTF_8),"HmacSHA1"));return Base64.getEncoder().encodeToString(mac.doFinal(text.getBytes(StandardCharsets.UTF_8)));}
  catch(GeneralSecurityException failure){throw new IllegalStateException("当前环境不支持审核服务签名算法");}
 }
}
