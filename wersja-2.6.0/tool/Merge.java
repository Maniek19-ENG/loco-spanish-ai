import com.android.tools.smali.dexlib2.*;import com.android.tools.smali.dexlib2.iface.*;import com.android.tools.smali.dexlib2.iface.instruction.*;import com.android.tools.smali.dexlib2.iface.instruction.formats.*;import com.android.tools.smali.dexlib2.iface.reference.*;import com.android.tools.smali.dexlib2.immutable.*;import com.android.tools.smali.dexlib2.immutable.instruction.*;import com.android.tools.smali.dexlib2.immutable.reference.*;import com.android.tools.smali.dexlib2.rewriter.*;import com.android.tools.smali.dexlib2.writer.pool.*;import java.io.*;import java.nio.file.*;import java.util.*;
public class Merge{
 static final String P="Lcom/locospanish/ai/";
 static final String[] REP={"personality/PersonalityEngine","realtime/SpokenRoastPolicy","realtime/GeminiLiveClient","realtime/GeminiPreview","realtime/GeminiProtocol","tutor/TopicLessons"};
 static Map<Long,Long> COL=new HashMap<>();static int cols=0,refs=0;
 static long c(long x){long a=x>>>24,r=(x>>16)&255,g=(x>>8)&255,b=x&255;switch((int)x){case (int)0xff19e6d0L:return 0xffff4a38L;case (int)0xff80fff2L:return 0xffffa090L;case (int)0xff77a8d9L:return 0xffffc46bL;case (int)0xff8baeadL:return 0xffd6bab4L;case (int)0xffe9fffcL:return 0xfffff4f0L;case (int)0xff010708L:return 0xff080202L;case (int)0xe608191cL:return 0xe61c0a09L;case (int)0xff071215L:return 0xff160808L;case (int)0x334dfff0L:return 0x55ff5a48L;case (int)0xff073337L:return 0xff43140fL;}
  if(g>r&&b>r)return (a<<24)|(Math.max(g,b)<<16)|((r/2+Math.min(g,b)/6)<<8)|(r/2+Math.min(g,b)/7);return x;}
 static Instruction fix(String cls,Instruction i){
  if(cls.startsWith(P+"ui/")){
   if(i instanceof WideLiteralInstruction&&i instanceof OneRegisterInstruction){long v=((WideLiteralInstruction)i).getWideLiteral();int reg=((OneRegisterInstruction)i).getRegisterA();
    if((i.getOpcode()==Opcode.CONST_WIDE||i.getOpcode()==Opcode.CONST_WIDE_32)&&v>0xffffffL&&v<=0xffffffffL){long n=c(v);if(n!=v){cols++;return i.getOpcode()==Opcode.CONST_WIDE?new ImmutableInstruction51l(Opcode.CONST_WIDE,reg,n):new ImmutableInstruction31i(Opcode.CONST_WIDE_32,reg,(int)n);}}
    if(i.getOpcode()==Opcode.CONST&&Arrays.asList(0x1000c3c0L,268486592L,336826001L,857922000L,860749808L).contains(v)){long n=c(v);cols++;return new ImmutableInstruction31i(Opcode.CONST,reg,(int)n);}}}
  if(i instanceof ReferenceInstruction&&((ReferenceInstruction)i).getReference() instanceof MethodReference){MethodReference m=(MethodReference)((ReferenceInstruction)i).getReference();
   if(m.getDefiningClass().equals(P+"ui/LocoAppKt;")||(cls.contains("/LocoAppKt")&&m.getDefiningClass().equals("Landroidx/compose/material3/MaterialThemeKt;")&&m.getName().equals("MaterialTheme"))){String n=m.getName(),t=null;if(n.equals("MaterialTheme"))t="LocoTheme";if(n.equals("LiveScreen")||n.equals("Orb"))t=n;if(n.equals("LocoApp")&&cls.contains("MainActivity"))t="LocoRoot";
    if(t!=null){refs++;Reference r=new ImmutableMethodReference(P+"ui/LiveUiKt;",t,m.getParameterTypes(),m.getReturnType());
     if(i instanceof Instruction35c){Instruction35c q=(Instruction35c)i;return new ImmutableInstruction35c(q.getOpcode(),q.getRegisterCount(),q.getRegisterC(),q.getRegisterD(),q.getRegisterE(),q.getRegisterF(),q.getRegisterG(),r);}
     Instruction3rc q=(Instruction3rc)i;return new ImmutableInstruction3rc(q.getOpcode(),q.getStartRegister(),q.getRegisterCount(),r);}}}
  return i;}
 static String CUR="";
 static Map<String,String> S=new LinkedHashMap<>();static Map<String,Integer> hits=new TreeMap<>();
 public static void main(String[] a)throws Exception{
  List<String> L=Files.readAllLines(Paths.get(a[3]));for(String l:L){if(l.isBlank())continue;String[] p=l.split("\t");S.put(p[0].replace("\\n","\n"),p[1].replace("\\n","\n"));}
  DexFile old=DexFileFactory.loadDexFile(a[0],Opcodes.forApi(26)),mine=DexFileFactory.loadDexFile(a[1],Opcodes.forApi(26));
  DexRewriter rw=new DexRewriter(new RewriterModule(){public Rewriter<Instruction> getInstructionRewriter(Rewriters r){return i->{if(i.getOpcode()==Opcode.CONST_STRING||i.getOpcode()==Opcode.CONST_STRING_JUMBO){String s=((StringReference)((ReferenceInstruction)i).getReference()).getString();int reg=((OneRegisterInstruction)i).getRegisterA();String n=S.get(s);if(n!=null){hits.merge(s,1,Integer::sum);s=n;}
    Reference f=new ImmutableStringReference(s);return i.getOpcode()==Opcode.CONST_STRING?new ImmutableInstruction21c(Opcode.CONST_STRING,reg,f):new ImmutableInstruction31c(Opcode.CONST_STRING_JUMBO,reg,f);}return fix(CUR,i);};}});
  List<ClassDef> rest=new ArrayList<>(),app=new ArrayList<>();Set<String> dropped=new TreeSet<>();
  for(ClassDef c:old.getClasses()){String t=c.getType();if(!t.startsWith(P)){rest.add(c);continue;}boolean d=false;for(String r:REP)if(t.equals(P+r+";")||t.startsWith(P+r+"$"))d=true;if(d)dropped.add(t);else {CUR=t;app.add(ImmutableClassDef.of(rw.getClassDefRewriter().rewrite(c)));}}
  for(ClassDef c:mine.getClasses())app.add(c);
  DexPool.writeTo(a[2]+"/classes2.dex",new ImmutableDexFile(old.getOpcodes(),rest));DexPool.writeTo(a[2]+"/classes4.dex",new ImmutableDexFile(old.getOpcodes(),app));
  System.out.println("dropped "+dropped);System.out.println("kolory "+cols+" przekierowania "+refs);System.out.println("strings "+hits.size()+"/"+S.size());for(String s:S.keySet())if(!hits.containsKey(s))System.out.println("MISS "+s);
 }}
