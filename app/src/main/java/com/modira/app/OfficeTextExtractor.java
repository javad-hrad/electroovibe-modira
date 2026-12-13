package com.modira.app;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.*;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/** Lightweight offline text extraction for DOCX/XLSX and plain text/CSV files. */
public final class OfficeTextExtractor {
    private OfficeTextExtractor() {}
    public static String extract(InputStream source, String uri) throws IOException {
        if (source == null) throw new FileNotFoundException("فایل قابل خواندن نیست.");
        byte[] bytes;
        try (InputStream in=source; ByteArrayOutputStream out=new ByteArrayOutputStream()) {
            byte[] b=new byte[8192]; int n; while((n=in.read(b))!=-1){ if(out.size()+n>25*1024*1024) throw new IOException("حجم فایل بیش از ۲۵ مگابایت است."); out.write(b,0,n); } bytes=out.toByteArray();
        }
        String lower=uri==null?"":uri.toLowerCase(Locale.ROOT);
        if(lower.contains(".docx") || lower.contains("wordprocessingml")) return extractDocx(bytes);
        if(lower.contains(".xlsx") || lower.contains("spreadsheetml")) return extractXlsx(bytes);
        if(lower.contains(".doc") || lower.contains(".xls")) throw new IOException("قالب‌های قدیمی DOC/XLS پشتیبانی نمی‌شوند؛ فایل را با فرمت DOCX/XLSX ذخیره کنید.");
        return new String(bytes,StandardCharsets.UTF_8);
    }
    private static Map<String,byte[]> unzip(byte[] data) throws IOException {
        Map<String,byte[]> entries=new HashMap<>();
        try(ZipInputStream z=new ZipInputStream(new ByteArrayInputStream(data))){ ZipEntry e; byte[] b=new byte[8192]; while((e=z.getNextEntry())!=null){ if(e.isDirectory()) continue; ByteArrayOutputStream out=new ByteArrayOutputStream(); int n; while((n=z.read(b))!=-1){ if(out.size()+n>20*1024*1024) throw new IOException("بخش داخلی فایل بیش از حد بزرگ است."); out.write(b,0,n); } entries.put(e.getName(),out.toByteArray()); } }
        return entries;
    }
    private static String xml(byte[] b){ return b==null?"":new String(b,StandardCharsets.UTF_8); }
    private static String clean(String s){ return s.replaceAll("<[^>]+>"," ").replace("&amp;","&").replace("&lt;","<").replace("&gt;",">").replace("&quot;", "\"").replace("&apos;","'").replaceAll("\\s+"," ").trim(); }
    private static String extractDocx(byte[] data) throws IOException {
        String doc=xml(unzip(data).get("word/document.xml")); if(doc.isEmpty()) throw new IOException("ساختار DOCX معتبر نیست.");
        StringBuilder out=new StringBuilder(); Matcher paragraphs=Pattern.compile("<w:p\\b[^>]*>(.*?)</w:p>",Pattern.DOTALL).matcher(doc);
        while(paragraphs.find()){ Matcher m=Pattern.compile("<w:t[^>]*>(.*?)</w:t>",Pattern.DOTALL).matcher(paragraphs.group(1)); StringBuilder line=new StringBuilder(); while(m.find()) line.append(clean(m.group(1))); if(line.length()>0) out.append(line).append('\n'); }
        if(out.length()==0){ Matcher m=Pattern.compile("<w:t[^>]*>(.*?)</w:t>",Pattern.DOTALL).matcher(doc); while(m.find()) out.append(clean(m.group(1))).append(' '); }
        return out.toString().trim();
    }
    private static String extractXlsx(byte[] data) throws IOException {
        Map<String,byte[]> z=unzip(data); String shared=xml(z.get("xl/sharedStrings.xml")); List<String> strings=new ArrayList<>();
        Matcher si=Pattern.compile("<si>(.*?)</si>",Pattern.DOTALL).matcher(shared);
        while(si.find()){ Matcher t=Pattern.compile("<t[^>]*>(.*?)</t>",Pattern.DOTALL).matcher(si.group(1)); StringBuilder v=new StringBuilder(); while(t.find()) v.append(clean(t.group(1))); strings.add(v.toString()); }
        StringBuilder out=new StringBuilder(); int sheet=1;
        while(z.containsKey("xl/worksheets/sheet"+sheet+".xml")){
            String xml=xml(z.get("xl/worksheets/sheet"+sheet+".xml")); Matcher row=Pattern.compile("<row[^>]*>(.*?)</row>",Pattern.DOTALL).matcher(xml);
            while(row.find()){ Matcher cell=Pattern.compile("<c([^>]*)>(.*?)</c>",Pattern.DOTALL).matcher(row.group(1)); boolean first=true;
                while(cell.find()){ if(!first) out.append(" | "); first=false; String attrs=cell.group(1), body=cell.group(2), value=""; Matcher vm=Pattern.compile("<v>(.*?)</v>",Pattern.DOTALL).matcher(body);
                    if(vm.find()){ value=clean(vm.group(1)); if(attrs.contains("t=\"s\"")){ try{value=strings.get(Integer.parseInt(value));}catch(Exception ignored){}} }
                    else { Matcher im=Pattern.compile("<t[^>]*>(.*?)</t>",Pattern.DOTALL).matcher(body); if(im.find()) value=clean(im.group(1)); }
                    out.append(value);
                } out.append('\n');
            } sheet++;
        }
        if(out.length()==0) throw new IOException("هیچ سلول قابل‌خواندنی در فایل Excel پیدا نشد."); return out.toString().trim();
    }
}
