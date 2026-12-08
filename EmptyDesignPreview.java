import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import java.io.File;
public class EmptyDesignPreview {
 static void layout(Container p){p.doLayout();for(Component c:p.getComponents())if(c instanceof Container k)layout(k);}
 public static void main(String[] args)throws Exception{SwingUtilities.invokeAndWait(()->{try{
 ExamBankApp.style(); JTable t=new JTable(new Object[0][3],new Object[]{"Filename","Subject","Size"});t.setAutoCreateRowSorter(true);t.getTableHeader().setDefaultRenderer(WorkspaceDesign.headerRenderer());
 JPanel p=WorkspaceDesign.listPanel(t,"No files yet. Attach an existing exam or reference document.");p.setSize(780,420);layout(p);
 BufferedImage image=new BufferedImage(780,420,BufferedImage.TYPE_INT_RGB);Graphics2D g=image.createGraphics();p.printAll(g);g.dispose();ImageIO.write(image,"png",new File("out/previews/empty-files.png"));
 }catch(Exception e){throw new RuntimeException(e);}});}
}
