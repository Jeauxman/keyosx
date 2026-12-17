package gaem;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Pattern;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import org.apache.camel.Exchange;
import org.apache.camel.builder.RouteBuilder;
import org.apache.camel.impl.DefaultCamelContext;

/** Direct Facebook Page text publishing. No Windsor dependency. */
public class MetaPublisher {
 static final String VERSION="v27.0";
 static final Pattern POST_ID=Pattern.compile("\\\"id\\\"\\s*:\\s*\\\"([0-9_]+)\\\"");
 static String approval(String page,String message) throws Exception {
  return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest((page+"\n"+message).getBytes(StandardCharsets.UTF_8)));
 }
 static String options(boolean proxyEnabled) {
  String opts="?throwExceptionOnFailure=false&httpMethod=POST&responseTimeout=15000&connectTimeout=10000";
  String proxy=System.getenv("HTTPS_PROXY");
  if(proxyEnabled&&proxy!=null&&!proxy.isBlank()) { var p=URI.create(proxy);opts+="&proxyAuthScheme=http&proxyAuthHost="+p.getHost()+"&proxyAuthPort="+p.getPort(); }
  return opts;
 }
 static String publish(String page,String message,String approved,String token,Path receipts,String base,boolean proxyEnabled) throws Exception {
  if(!page.matches("[0-9]+")||message.isBlank()||message.length()>60000) throw new IllegalArgumentException("Invalid Page ID or message");
  if(!approval(page,message).equals(approved)) throw new IllegalArgumentException("Exact post approval required");
  if(token==null||token.isBlank()) throw new IllegalArgumentException("META_PAGE_ACCESS_TOKEN required");
  Files.createDirectories(receipts); Path receipt=receipts.resolve(approved+".receipt");
  // Atomic reservation: do not automatically repeat an ambiguous POST attempt.
  Files.writeString(receipt,"attempt_started\n",StandardOpenOption.CREATE_NEW,StandardOpenOption.WRITE);
  try(var context=new DefaultCamelContext()) {
   context.addRoutes(new RouteBuilder(){public void configure(){
    errorHandler(noErrorHandler());
    from("direct:publish-page").routeId("facebook-page-publish")
      .setHeader(Exchange.HTTP_METHOD,constant("POST"))
      .setHeader(Exchange.CONTENT_TYPE,constant("application/x-www-form-urlencoded"))
      .to(base+"/"+VERSION+"/"+page+"/feed"+options(proxyEnabled))
      .convertBodyTo(String.class);
   }});
   context.start();
   try(var producer=context.createProducerTemplate()) {
    var result=producer.request("direct:publish-page",e->{ e.getMessage().setHeader("Authorization","Bearer "+token); e.getMessage().setBody("message="+URLEncoder.encode(message,StandardCharsets.UTF_8)); });
    if(result.isFailed()) throw new IllegalStateException("Request outcome uncertain; inspect Page before retrying");
    var m=result.getMessage(); var status=m.getHeader(Exchange.HTTP_RESPONSE_CODE,Integer.class);String body=m.getBody(String.class);
    if(status==null||status<200||status>=300) {Files.writeString(receipt,"provider_http_status="+status+"\n",StandardOpenOption.APPEND);throw new IllegalStateException("Provider HTTP "+status+"; inspect before retrying");}
    var match=POST_ID.matcher(body==null?"":body);
    if(!match.find()) throw new IllegalStateException("No post ID returned; inspect Page before retrying");
    String id=match.group(1);Files.writeString(receipt,"post_id="+id+"\n",StandardOpenOption.APPEND);return id;
   }
  }
 }
 static void selfTest() throws Exception {
  var received=new AtomicInteger(); var endpoint=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
  endpoint.createContext("/"+VERSION+"/123/feed",e->{
   String body=new String(e.getRequestBody().readAllBytes(),StandardCharsets.UTF_8);
   boolean pass=e.getRequestMethod().equals("POST")&&"Bearer dummy-test-only".equals(e.getRequestHeaders().getFirst("Authorization"))&&body.equals("message=Hello+GAEM%21");
   if(pass)received.incrementAndGet(); byte[] reply=(pass?"{\"id\":\"123_456\"}":"{}").getBytes(StandardCharsets.UTF_8);e.sendResponseHeaders(pass?200:400,reply.length);e.getResponseBody().write(reply);e.close();
  });endpoint.start();
  Path receipts=Files.createTempDirectory("meta-publish-test");String base="http://127.0.0.1:"+endpoint.getAddress().getPort();String message="Hello GAEM!",approve=approval("123",message);
  try {
   try{publish("123",message,"wrong","dummy-test-only",receipts,base,false);throw new AssertionError("Approval ignored");}catch(IllegalArgumentException expected){System.out.println("PASS: unapproved post blocked");}
   try{publish("123",message,approve,null,receipts,base,false);throw new AssertionError("Token not enforced");}catch(IllegalArgumentException expected){System.out.println("PASS: missing token blocked");}
   if(!publish("123",message,approve,"dummy-test-only",receipts,base,false).equals("123_456")||received.get()!=1)throw new AssertionError("Incorrect result");System.out.println("PASS: direct Meta HTTP contract sent through Camel; simulated provider post ID captured");
   try{publish("123",message,approve,"dummy-test-only",receipts,base,false);throw new AssertionError("Duplicate sent");}catch(FileAlreadyExistsException expected){System.out.println("PASS: duplicate attempt blocked");}
   if(received.get()!=1)throw new AssertionError("Unexpected send count");
  }finally{endpoint.stop(0);try(var stream=Files.list(receipts)){for(Path p:stream.toList())Files.delete(p);}Files.delete(receipts);}
 }
 public static void main(String[] args) throws Exception {
  if(args.length==1&&args[0].equals("self-test")){selfTest();return;}
  if(args.length==3&&args[0].equals("prepare")){String page=args[1],msg=Files.readString(Path.of(args[2]));if(!page.matches("[0-9]+")||msg.isBlank()||msg.length()>60000)throw new IllegalArgumentException("Invalid post");System.out.println("Review page "+page+" and exact message:\n"+msg+"\nApproval SHA-256: "+approval(page,msg));return;}
  if(args.length==5&&args[0].equals("publish")){String msg=Files.readString(Path.of(args[2]));System.out.println("Provider post ID: "+publish(args[1],msg,args[3],System.getenv("META_PAGE_ACCESS_TOKEN"),Path.of(args[4]),"https://graph.facebook.com",true));return;}
  throw new IllegalArgumentException("Usage: self-test | prepare PAGE_ID MESSAGE_FILE | publish PAGE_ID MESSAGE_FILE APPROVED_HASH RECEIPT_DIRECTORY");
 }
}
