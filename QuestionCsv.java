import java.io.*;
import java.util.*;

public final class QuestionCsv {
    public static final String HEADER="topic,type,difficulty,points,question,options,answer,explanation";
    public static String template() {
        return HEADER+"\r\nAlgebra,Multiple choice,Easy,1,What is 2 + 2?,3|4|5|6,B,Add the two numbers.\r\nScience,True / false,Easy,1,Water is a compound.,,True,Water contains hydrogen and oxygen.\r\n";
    }
    public static List<Bank.Question> parse(String csv,String subject) throws IOException {
        if(csv.startsWith("\uFEFF")) csv=csv.substring(1);
        List<List<String>> rows=rows(csv);
        if(rows.isEmpty() || !String.join(",",rows.get(0)).equals(HEADER)) throw new IOException("Use the supplied CSV template and keep its header unchanged.");
        List<Bank.Question> result=new ArrayList<>();
        for(int i=1;i<rows.size();i++) {
            List<String> r=rows.get(i); if(r.size()==1 && r.get(0).isBlank()) continue;
            if(r.size()!=8) throw new IOException("Row "+(i+1)+": expected 8 columns.");
            try {
                Bank.Question q=new Bank.Question(Bank.id(),subject,r.get(0).strip(),r.get(1).strip(),r.get(2).strip(),Integer.parseInt(r.get(3).strip()),r.get(4).strip(),r.get(5).replace('|','\n').strip(),r.get(6).strip(),r.get(7).strip());
                Bank.validate(q); result.add(q);
            } catch(IllegalArgumentException e) { throw new IOException("Row "+(i+1)+": "+e.getMessage()); }
        }
        if(result.isEmpty()) throw new IOException("The CSV contains no questions.");
        if(result.size()>1000) throw new IOException("Import at most 1,000 questions at a time.");
        return result;
    }
    private static List<List<String>> rows(String text) throws IOException {
        List<List<String>> rows=new ArrayList<>(); List<String> row=new ArrayList<>(); StringBuilder cell=new StringBuilder();
        boolean quoted=false,closed=false;
        for(int i=0;i<text.length();i++) {
            char c=text.charAt(i);
            if(quoted) {
                if(c=='"') { if(i+1<text.length() && text.charAt(i+1)=='"') { cell.append('"'); i++; } else { quoted=false; closed=true; } }
                else cell.append(c);
            } else if(c==',') { row.add(cell.toString()); cell.setLength(0); closed=false; }
            else if(c=='\r' || c=='\n') { if(c=='\r' && i+1<text.length() && text.charAt(i+1)=='\n') i++; row.add(cell.toString()); rows.add(row); row=new ArrayList<>(); cell.setLength(0); closed=false; }
            else if(c=='"' && cell.length()==0 && !closed) quoted=true;
            else { if(closed || c=='"') throw new IOException("Invalid CSV quoting."); cell.append(c); }
        }
        if(quoted) throw new IOException("Unclosed quote in CSV.");
        if(cell.length()>0 || !row.isEmpty() || closed) { row.add(cell.toString()); rows.add(row); }
        return rows;
    }
}
