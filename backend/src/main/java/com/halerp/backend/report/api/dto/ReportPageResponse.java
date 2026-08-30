package com.halerp.backend.report.api.dto;
import java.util.*;
public record ReportPageResponse(List<Map<String,Object>> content,int number,int size,long totalElements,int totalPages,boolean first,boolean last,Map<String,Object> summary){}
