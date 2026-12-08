import java.awt.*;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import javax.swing.*;
import javax.imageio.ImageIO;
public class LoginPreview {
 static void layout(Container c) { c.doLayout(); for(Component x:c.getComponents()) if(x instanceof Container k) layout(k); }
 static void render(JPanel p,String name,int w,int h) throws Exception { p.setSize(w,h); layout(p); BufferedImage b=new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB); Graphics2D g=b.createGraphics(); p.printAll(g); g.dispose(); ImageIO.write(b,"png",Path.of("out/previews",name+".png").toFile()); }
 public static void main(String[] args) throws Exception { SwingUtilities.invokeAndWait(()->{ try {
  ExamBankApp.style(); CipherMintLogin p=new CipherMintLogin(new CipherMintLogin.Actions(){ public void login(String u,char[] p){} public void register(String u,String n,char[] p){} });
  render(p,"ciphermint-login",1300,810); render(p,"ciphermint-login-small",1060,690);
  p.showRegister(); render(p,"ciphermint-register-small",1060,690);
 } catch(Exception e){throw new RuntimeException(e);} }); }
}
