import java.io.*;
import java.util.*;

/** Domain model and explicit, bounded binary format. No Java object deserialization. */
public final class Bank {
    public String teacher = "";
    public final List<Subject> subjects = new ArrayList<>();
    public final List<Question> questions = new ArrayList<>();
    public final List<Exam> exams = new ArrayList<>();
    public final List<Attachment> files = new ArrayList<>();
    public final List<String> activity = new ArrayList<>();
    public record Subject(String id, String name, String grade, String year) {
        @Override public String toString() { return name + (grade.isBlank() ? "" : " · " + grade); }
    }
    public record Question(String id, String subject, String topic, String type, String difficulty,
                           int points, String prompt, String options, String answer, String explanation) {
        @Override public String toString() { return prompt.replace('\n',' '); }
    }
    public static final class Exam {
        public String id = id(), subject, title, instructions, status = "Draft";
        public final List<Question> questions = new ArrayList<>();
        public int points() { return questions.stream().mapToInt(Question::points).sum(); }
        public Exam copy() {
            Exam e = new Exam(); e.subject=subject; e.title=title.substring(0,Math.min(title.length(),170))+" (copy)"; e.instructions=instructions;
            e.questions.addAll(questions); return e;
        }
    }
    public record Attachment(String id, String subject, String name, byte[] bytes) {}
    public static String id() { return UUID.randomUUID().toString(); }
    public String subjectName(String id) { return subjects.stream().filter(s->s.id().equals(id)).map(Subject::name).findFirst().orElse("Unknown subject"); }
    public void log(String event) {
        activity.add(0, java.time.LocalDateTime.now().withNano(0).toString().replace('T',' ') + "  ·  " + event);
        while(activity.size()>200) activity.remove(activity.size()-1);
    }
    public static void validate(Question q) {
        if(q.prompt().isBlank() || q.topic().isBlank() || q.answer().isBlank()) throw new IllegalArgumentException("Enter a question, topic, and answer or marking guide.");
        if(q.topic().length()>100 || q.prompt().length()>10000 || q.answer().length()>10000 || q.options().length()>10000 || q.explanation().length()>10000) throw new IllegalArgumentException("Topics must be at most 100 characters; other question fields at most 10,000.");
        if(q.points()<1 || q.points()>100) throw new IllegalArgumentException("Points must be between 1 and 100.");
        if(!List.of("Multiple choice","True / false","Short answer","Essay").contains(q.type())) throw new IllegalArgumentException("Unknown question type.");
        if(!List.of("Easy","Medium","Hard").contains(q.difficulty())) throw new IllegalArgumentException("Difficulty must be Easy, Medium, or Hard.");
        if(q.type().equals("Multiple choice")) {
            String[] opts=q.options().split("\\R");
            if(opts.length<2 || opts.length>6 || Arrays.stream(opts).anyMatch(String::isBlank)) throw new IllegalArgumentException("Multiple choice needs 2–6 nonempty options, one per line.");
            String a=q.answer().strip().toUpperCase(Locale.ROOT);
            if(a.length()!=1 || a.charAt(0)<'A' || a.charAt(0)>='A'+opts.length) throw new IllegalArgumentException("For multiple choice, enter the correct option letter (A–F).");
        }
        if(q.type().equals("True / false") && !List.of("true","false").contains(q.answer().strip().toLowerCase(Locale.ROOT))) throw new IllegalArgumentException("The answer must be True or False.");
    }
    public static List<Question> selectRandom(List<Question> pool, int count, Random random) {
        if(count<1 || count>pool.size()) throw new IllegalArgumentException("Not enough matching questions. Available: " + pool.size());
        List<Question> copy=new ArrayList<>(pool); Collections.shuffle(copy, random); return new ArrayList<>(copy.subList(0,count));
    }
    public byte[] encode() throws IOException {
        validateBank();
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();
        try(DataOutputStream d=new DataOutputStream(bytes)) {
            d.writeInt(1); str(d,teacher); d.writeInt(subjects.size());
            for(Subject s:subjects) { str(d,s.id()); str(d,s.name()); str(d,s.grade()); str(d,s.year()); }
            d.writeInt(questions.size()); for(Question q:questions) writeQuestion(d,q);
            d.writeInt(exams.size()); for(Exam e:exams) {
                str(d,e.id); str(d,e.subject); str(d,e.title); str(d,e.instructions); str(d,e.status);
                d.writeInt(e.questions.size()); for(Question q:e.questions) writeQuestion(d,q);
            }
            d.writeInt(files.size()); for(Attachment f:files) { str(d,f.id()); str(d,f.subject()); str(d,f.name()); d.writeInt(f.bytes().length); d.write(f.bytes()); }
            d.writeInt(activity.size()); for(String a:activity) str(d,a);
        }
        if(bytes.size()>64*1024*1024) throw new IOException("Bank limit is 64 MiB. Remove large attachments before adding more.");
        return bytes.toByteArray();
    }
    private void validateBank() throws IOException {
        if(teacher.isBlank() || teacher.length()>100 || subjects.size()>1000 || questions.size()>10000 || exams.size()>1000 || files.size()>1000 || activity.size()>200) throw new IOException("Bank contains invalid fields or exceeds its item limits.");
        Set<String> ids=new HashSet<>(); long estimated=0;
        for(Subject s:subjects) {
            if(!ids.add(s.id()) || s.name().isBlank() || s.name().length()>100 || s.grade().length()>80 || s.year().length()>40) throw new IOException("Invalid subject.");
        }
        try {
            for(Question q:questions) { validate(q); if(!ids.contains(q.subject())) throw new IOException("Question subject is missing."); }
            for(Exam e:exams) {
                if(e.title.isBlank() || e.title.length()>200 || e.instructions.length()>10000 || e.questions.isEmpty() || e.questions.size()>500 || !ids.contains(e.subject) || !List.of("Draft","Finalized","Archived").contains(e.status)) throw new IOException("Invalid exam or exam limit exceeded.");
                for(Question q:e.questions) { validate(q); if(!q.subject().equals(e.subject)) throw new IOException("Exam questions must belong to its subject."); }
            }
        } catch(IllegalArgumentException e) { throw new IOException(e.getMessage(),e); }
        for(Attachment f:files) { estimated+=f.bytes().length; if(!ids.contains(f.subject()) || f.name().length()>255 || f.bytes().length>10*1024*1024) throw new IOException("Invalid attachment or attachment exceeds 10 MiB."); }
        if(estimated>64*1024*1024) throw new IOException("Bank attachments exceed the 64 MiB bank limit.");
    }
    public static Bank decode(byte[] bytes) throws IOException {
        try(DataInputStream d=new DataInputStream(new ByteArrayInputStream(bytes))) {
            if(d.readInt()!=1) throw new IOException("Unsupported bank version.");
            Bank b=new Bank(); b.teacher=str(d);
            int n=count(d,1000); for(int i=0;i<n;i++) b.subjects.add(new Subject(str(d),str(d),str(d),str(d)));
            n=count(d,10000); for(int i=0;i<n;i++) b.questions.add(readQuestion(d));
            n=count(d,1000); for(int i=0;i<n;i++) {
                Exam e=new Exam(); e.id=str(d); e.subject=str(d); e.title=str(d); e.instructions=str(d); e.status=str(d);
                int k=count(d,500); for(int j=0;j<k;j++) e.questions.add(readQuestion(d)); b.exams.add(e);
            }
            n=count(d,1000); for(int i=0;i<n;i++) {
                String id=str(d), sub=str(d), name=str(d); int size=count(d,10*1024*1024);
                byte[] content=d.readNBytes(size); if(content.length!=size) throw new EOFException(); b.files.add(new Attachment(id,sub,name,content));
            }
            n=count(d,200); for(int i=0;i<n;i++) b.activity.add(str(d));
            if(d.available()!=0) throw new IOException("Unexpected bank data."); b.validateBank(); return b;
        }
    }
    private static void writeQuestion(DataOutputStream d, Question q) throws IOException {
        str(d,q.id()); str(d,q.subject()); str(d,q.topic()); str(d,q.type()); str(d,q.difficulty()); d.writeInt(q.points());
        str(d,q.prompt()); str(d,q.options()); str(d,q.answer()); str(d,q.explanation());
    }
    private static Question readQuestion(DataInputStream d) throws IOException {
        Question q=new Question(str(d),str(d),str(d),str(d),str(d),d.readInt(),str(d),str(d),str(d),str(d));
        try { validate(q); } catch(IllegalArgumentException e) { throw new IOException("Invalid question in bank.",e); } return q;
    }
    private static void str(DataOutputStream d,String s) throws IOException { byte[] b=s.getBytes(java.nio.charset.StandardCharsets.UTF_8); d.writeInt(b.length); d.write(b); }
    private static String str(DataInputStream d) throws IOException { int n=count(d,100000); byte[] b=d.readNBytes(n); if(b.length!=n) throw new EOFException(); return new String(b,java.nio.charset.StandardCharsets.UTF_8); }
    private static int count(DataInputStream d,int max) throws IOException { int n=d.readInt(); if(n<0 || n>max) throw new IOException("Invalid or excessive bank data."); return n; }
}
