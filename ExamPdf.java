import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.*;
import java.util.List;
import javax.imageio.ImageIO;

/** Self-contained PDF export, rasterized at 150 dpi for Unicode font support. */
public final class ExamPdf {
    public static List<String> lines(Bank bank,Bank.Exam exam,boolean answers) {
        List<String> lines=new ArrayList<>();
        lines.add(answers ? "CONFIDENTIAL · TEACHER ANSWER KEY" : "STUDENT EXAMINATION");
        lines.add(exam.title); lines.add(bank.subjectName(exam.subject)+"  |  "+exam.questions.size()+" questions  |  "+exam.points()+" points");
        lines.add("");
        if(!answers) { lines.add("Name: __________________________________  Section: ______________"); lines.add("Date: ___________________  Score: __________"); lines.add(""); }
        if(!exam.instructions.isBlank()) { lines.add("Instructions"); lines.add(exam.instructions); lines.add(""); }
        int i=0;
        for(Bank.Question q:exam.questions) {
            lines.add((++i)+". "+q.prompt()+"  ["+q.points()+ (q.points()==1 ? " point]" : " points]"));
            if(q.type().equals("Multiple choice")) { int j=0; for(String o:q.options().split("\\R")) lines.add("     "+(char)('A'+j++)+". "+o); }
            if(answers) { lines.add("Answer / marking guide: "+q.answer()); if(!q.explanation().isBlank()) lines.add("Explanation: "+q.explanation()); }
            else if(q.type().equals("True / false")) lines.add("     Answer: ____________________");
            else if(q.type().equals("Short answer") || q.type().equals("Essay")) {
                for(int j=0;j<(q.type().equals("Essay")?5:2);j++) lines.add("     ______________________________________________________________");
            }
            lines.add("");
        }
        return lines;
    }
    public static String preview(Bank bank,Bank.Exam exam,boolean answers) { return String.join("\n",lines(bank,exam,answers)); }
    public static void export(Path target,Bank bank,Bank.Exam exam,boolean answers) throws IOException {
        if(!exam.status.equals("Finalized") && !exam.status.equals("Archived")) throw new IOException("Finalize the exam before exporting.");
        BankStore.atomicWrite(target,pdf(lines(bank,exam,answers)),false);
    }
    static byte[] pdf(List<String> input) throws IOException {
        int w=1240,h=1754,margin=95,lineHeight=36;
        Font font=new Font("SansSerif",Font.PLAIN,25);
        BufferedImage measure=new BufferedImage(1,1,BufferedImage.TYPE_INT_RGB); Graphics2D mg=measure.createGraphics(); mg.setFont(font);
        List<String> wrapped=new ArrayList<>();
        for(String raw:input) for(String para:raw.split("\\R",-1)) {
            if(para.isEmpty()) { wrapped.add(""); continue; }
            String rest=para;
            while(mg.getFontMetrics().stringWidth(rest)>w-2*margin) {
                int end=rest.length(); while(end>1 && mg.getFontMetrics().stringWidth(rest.substring(0,end))>w-2*margin) end--;
                if(end<rest.length() && end>0 && Character.isHighSurrogate(rest.charAt(end-1))) end--;
                int space=rest.lastIndexOf(' ',end); if(space>end/2) end=space;
                wrapped.add(rest.substring(0,end)); rest=rest.substring(end).stripLeading();
            }
            wrapped.add(rest);
        }
        mg.dispose();
        int perPage=(h-2*margin-70)/lineHeight;
        int pageCount=Math.max(1,(wrapped.size()+perPage-1)/perPage);
        if(pageCount>250) throw new IOException("Export exceeds 250 pages. Split this exam into smaller papers.");
        List<byte[]> objects=new ArrayList<>(); objects.add(ascii("<< /Type /Catalog /Pages 2 0 R >>"));
        StringBuilder kids=new StringBuilder(); for(int p=0;p<pageCount;p++) kids.append(3+p*3).append(" 0 R ");
        objects.add(ascii("<< /Type /Pages /Count "+pageCount+" /Kids ["+kids+"] >>"));
        for(int p=0;p<pageCount;p++) {
            BufferedImage page=new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB); Graphics2D g=page.createGraphics();
            g.setColor(Color.WHITE); g.fillRect(0,0,w,h); g.setColor(new Color(25,39,57)); g.setFont(font); g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            for(int j=0;j<perPage && p*perPage+j<wrapped.size();j++) g.drawString(wrapped.get(p*perPage+j),margin,margin+30+j*lineHeight);
            g.setColor(new Color(110,120,132)); g.setFont(font.deriveFont(20f)); g.drawString("CIPHERMINT  /  "+(p+1)+" of "+pageCount,margin,h-55); g.dispose();
            ByteArrayOutputStream jpeg=new ByteArrayOutputStream(); ImageIO.write(page,"jpg",jpeg); page.flush();
            int pageId=3+p*3, imageId=pageId+1, contentId=pageId+2;
            objects.add(ascii("<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595.28 841.89] /Resources << /XObject << /Im "+imageId+" 0 R >> >> /Contents "+contentId+" 0 R >>"));
            objects.add(stream("/Type /XObject /Subtype /Image /Width "+w+" /Height "+h+" /ColorSpace /DeviceRGB /BitsPerComponent 8 /Filter /DCTDecode",jpeg.toByteArray()));
            objects.add(stream("",ascii("q 595.28 0 0 841.89 0 0 cm /Im Do Q")));
        }
        ByteArrayOutputStream out=new ByteArrayOutputStream(); out.write(ascii("%PDF-1.4\n")); List<Integer> offsets=new ArrayList<>();
        for(int i=0;i<objects.size();i++) { offsets.add(out.size()); out.write(ascii((i+1)+" 0 obj\n")); out.write(objects.get(i)); out.write(ascii("\nendobj\n")); }
        int xref=out.size(); out.write(ascii("xref\n0 "+(objects.size()+1)+"\n0000000000 65535 f \n"));
        for(int offset:offsets) out.write(ascii(String.format(Locale.ROOT,"%010d 00000 n \n",offset)));
        out.write(ascii("trailer\n<< /Size "+(objects.size()+1)+" /Root 1 0 R >>\nstartxref\n"+xref+"\n%%EOF\n")); return out.toByteArray();
    }
    private static byte[] ascii(String s) { return s.getBytes(StandardCharsets.US_ASCII); }
    private static byte[] stream(String props,byte[] bytes) throws IOException { ByteArrayOutputStream b=new ByteArrayOutputStream(); b.write(ascii("<< "+props+" /Length "+bytes.length+" >>\nstream\n")); b.write(bytes); b.write(ascii("\nendstream")); return b.toByteArray(); }
}
