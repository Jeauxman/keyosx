package gaem;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import org.apache.camel.Exchange;
import org.apache.camel.builder.RouteBuilder;
import org.apache.camel.impl.DefaultCamelContext;
public class CatalogRead {
 public static void main(String[] args) throws Exception {
  String proxy=System.getenv("HTTPS_PROXY");
  String opts="?throwExceptionOnFailure=false&httpMethod=GET&responseTimeout=15000&connectTimeout=10000";
  if(proxy!=null&&!proxy.isBlank()) { var p=URI.create(proxy);opts+="&proxyAuthScheme=http&proxyAuthHost="+p.getHost()+"&proxyAuthPort="+p.getPort(); }
  final String options=opts;
  try(var context=new DefaultCamelContext()) {
   context.addRoutes(new RouteBuilder(){public void configure(){
    from("direct:catalog").routeId("keyosx-catalog-read").to("https://keyosx.com/api/works"+options).convertBodyTo(String.class);
   }});
   context.start();
   try(var producer=context.createProducerTemplate()) {
    var result=producer.request("direct:catalog",e->e.getMessage().setHeader(Exchange.HTTP_METHOD,"GET"));
    if(result.isFailed()) throw new IllegalStateException("Camel route failed",result.getException());
    var msg=result.getMessage(); var status=msg.getHeader(Exchange.HTTP_RESPONSE_CODE,Integer.class);String body=msg.getBody(String.class);String contentType=msg.getHeader(Exchange.CONTENT_TYPE,String.class);
    if(status==null||status!=200||contentType==null||!contentType.contains("json")||body==null) throw new IllegalStateException("Unexpected API reply: "+status);
    Files.writeString(Path.of(args[0]),body);
    System.out.println("PASS: live catalog HTTP 200 application/json; received "+body.length()+" characters.");
   }
  }
 }
}
