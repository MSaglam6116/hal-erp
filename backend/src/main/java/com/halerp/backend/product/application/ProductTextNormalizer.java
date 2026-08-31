package com.halerp.backend.product.application;

import java.text.Normalizer;
import java.util.Locale;

public final class ProductTextNormalizer {
    private ProductTextNormalizer(){}
    public static String clean(String value){return value==null||value.isBlank()?null:value.trim().replaceAll("\\s+"," ");}
    public static String fold(String value){String clean=clean(value);if(clean==null)return "";return Normalizer.normalize(clean.replace('ı','i'),Normalizer.Form.NFKD).replaceAll("\\p{M}+","").toUpperCase(Locale.ROOT);}
    public static String search(String...values){StringBuilder result=new StringBuilder();for(String value:values){String folded=fold(value);if(!folded.isBlank()){if(!result.isEmpty())result.append(' ');result.append(folded);}}return result.length()>500?result.substring(0,500):result.toString();}
}
