package com.halerp.backend.onboarding.application;

import com.halerp.backend.shared.validation.InputRules;

import com.halerp.backend.customer.domain.*;
import com.halerp.backend.customer.persistence.CustomerRepository;
import com.halerp.backend.onboarding.domain.*;
import com.halerp.backend.organization.persistence.BranchRepository;
import com.halerp.backend.producer.domain.*;
import com.halerp.backend.producer.persistence.ProducerRepository;
import com.halerp.backend.product.persistence.ProductRepository;
import com.halerp.backend.shared.domain.UnitOfMeasure;
import org.springframework.stereotype.Component;

import java.math.*;
import java.util.*;
import java.util.regex.Pattern;

@Component
public class ImportRowValidator {
    private static final Pattern DIGITS = Pattern.compile("\\d+");
    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    private final CustomerRepository customers; private final ProducerRepository producers;
    private final ProductRepository products; private final BranchRepository branches;

    public ImportRowValidator(CustomerRepository customers, ProducerRepository producers,
                              ProductRepository products, BranchRepository branches) {
        this.customers = customers; this.producers = producers; this.products = products; this.branches = branches;
    }

    public Validation validate(UUID organizationId, ImportType type, Map<String, String> data) {
        return validate(organizationId,type,data,null);
    }

    public List<Validation> validateAll(UUID organizationId,ImportType type,List<Map<String,String>> rows){
        Lookup lookup=lookup(organizationId,type,rows);return rows.stream().map(data->validate(organizationId,type,data,lookup)).toList();
    }

    private Validation validate(UUID organizationId, ImportType type, Map<String, String> data,Lookup lookup) {
        try {
            rejectFormulaText(data, type);
            return switch (type) {
                case CUSTOMER -> party(organizationId, data, true, false,lookup);
                case PRODUCER -> party(organizationId, data, false, false,lookup);
                case PRODUCT -> product(organizationId, data,lookup);
                case CUSTOMER_OPENING_BALANCE -> party(organizationId, data, true, true,lookup);
                case PRODUCER_OPENING_BALANCE -> party(organizationId, data, false, true,lookup);
                case OPENING_INVENTORY -> inventory(organizationId, data,lookup);
            };
        } catch (IllegalArgumentException exception) {
            return Validation.invalid(exception.getMessage());
        }
    }

    private Validation party(UUID org, Map<String, String> d, boolean customer, boolean opening,Lookup lookup) {
        String nationalId = empty(d.get("national_id")), taxNumber = empty(d.get("tax_number"));
        validateIdentifiers(nationalId, taxNumber);
        if (opening) {
            if (nationalId == null && taxNumber == null) throw invalid("TCKN veya VKN zorunludur.");
            money(d.get("amount"), false); boundedRequired(d.get("reason"), "reason", 500);
        } else {
            boundedRequired(d.get("name"), "name", 200); bounded(d.get("tax_office"), "tax_office", 100);
            bounded(d.get("phone"), "phone", 30); bounded(d.get("city"), "city", 100);
            bounded(d.get("district"), "district", 100); bounded(d.get("address"), "address", 500);
            String email = empty(d.get("email")); if (email != null && !InputRules.isValidEmail(email)) throw invalid("email geçersiz.");
            String phone = empty(d.get("phone")); if (phone != null && !InputRules.isValidPhone(phone)) throw invalid("phone geçersiz.");
            for (String key : List.of("name", "tax_office", "city", "district", "address")) if (!InputRules.isSafeText(d.get(key))) throw invalid(key + " geçersiz karakterler içeriyor.");
            validatePartyType(d.get("type"), customer);
        }
        List<UUID> matches = lookup==null?(customer ? customerMatches(org, nationalId, taxNumber, opening ? null : d.get("name"))
                : producerMatches(org, nationalId, taxNumber, opening ? null : d.get("name"))):lookup.matches(customer,nationalId,taxNumber,opening?null:d.get("name"));
        if (matches.size() > 1) return Validation.invalid("Kimlik bilgileri birden fazla kayıtla eşleşiyor.");
        if (opening) return matches.isEmpty() ? Validation.invalid("Hesap sahibi bulunamadı.") : Validation.valid(matches.getFirst());
        return matches.isEmpty() ? Validation.valid(null) : Validation.matched(matches.getFirst(), "Aynı kimlik veya adla kayıt bulundu; eşleştir, atla veya açıkça yeni oluştur kararı verin.");
    }

    private static void validatePartyType(String value, boolean customer) {
        String type = required(value, "type").toUpperCase(Locale.ROOT);
        try {
            if (customer) CustomerType.valueOf(type);
            else ProducerType.valueOf(type);
        } catch (IllegalArgumentException exception) {
            String shownValue = type.length() <= 40 ? type : type.substring(0, 40) + "…";
            throw invalid("type alanındaki '" + shownValue + "' değeri geçersiz. Bireysel için INDIVIDUAL, şirket için COMPANY kullanın.");
        }
    }

    private Validation product(UUID org, Map<String, String> d,Lookup lookup) {
        String code = boundedRequired(d.get("code"), "code", 50).toUpperCase(Locale.ROOT);
        boundedRequired(d.get("name"), "name", 150); bounded(d.get("category"), "category", 100);
        bounded(d.get("variety"), "variety", 100); bounded(d.get("grade"), "grade", 100);
        UnitOfMeasure.valueOf(required(d.get("unit"), "unit").toUpperCase(Locale.ROOT));
        Optional<com.halerp.backend.product.domain.Product> existing=lookup==null?products.findByOrganizationIdAndCode(org,code):Optional.ofNullable(lookup.products.get(code));
        return existing
                .map(value -> Validation.matched(value.getId(), "Ürün kodu mevcut; eşleştir veya atla kararı verin."))
                .orElseGet(() -> Validation.valid(null));
    }

    private Validation inventory(UUID org, Map<String, String> d,Lookup lookup) {
        String branchCode = boundedRequired(d.get("branch_code"), "branch_code", 50).toUpperCase(Locale.ROOT);
        String productCode = boundedRequired(d.get("product_code"), "product_code", 50).toUpperCase(Locale.ROOT);
        BigDecimal quantity = number(d.get("quantity"), 3); if (quantity.signum() <= 0) throw invalid("quantity pozitif olmalıdır.");
        UnitOfMeasure unit = UnitOfMeasure.valueOf(required(d.get("unit"), "unit").toUpperCase(Locale.ROOT));
        String unitCost = empty(d.get("unit_cost")); if (unitCost != null) unitCost(unitCost);
        boundedRequired(d.get("reason"), "reason", 500);
        var branchMatches = lookup==null?branches.findAllByCompanyOrganizationIdAndCodeIn(org,List.of(branchCode)):lookup.branches.getOrDefault(branchCode,List.of());
        if (branchMatches.size() != 1) return Validation.invalid(branchMatches.isEmpty() ? "Şube kodu bulunamadı." : "Şube kodu organizasyonda belirsiz.");
        var product = lookup==null?products.findByOrganizationIdAndCode(org,productCode):Optional.ofNullable(lookup.products.get(productCode));
        if (product.isEmpty()) return Validation.invalid("Ürün kodu bulunamadı.");
        if (!branchMatches.getFirst().isActive() || !product.get().isActive()) return Validation.invalid("Şube veya ürün pasif.");
        if (product.get().getDefaultUnit() != unit) return Validation.invalid("Ürün birimi açılış stok birimiyle uyuşmuyor.");
        return Validation.valid(product.get().getId());
    }

    private List<UUID> customerMatches(UUID org, String national, String tax, String name) {
        Set<UUID> ids = new LinkedHashSet<>();
        if (national != null) customers.findByOrganizationIdAndNationalId(org, national).map(Customer::getId).ifPresent(ids::add);
        if (tax != null) customers.findByOrganizationIdAndTaxNumber(org, tax).map(Customer::getId).ifPresent(ids::add);
        if (ids.isEmpty() && national == null && tax == null && name != null)
            customers.findAllByOrganizationIdAndNameIgnoreCase(org, name.trim()).stream().map(Customer::getId).forEach(ids::add);
        return List.copyOf(ids);
    }
    private List<UUID> producerMatches(UUID org, String national, String tax, String name) {
        Set<UUID> ids = new LinkedHashSet<>();
        if (national != null) producers.findByOrganizationIdAndNationalId(org, national).map(Producer::getId).ifPresent(ids::add);
        if (tax != null) producers.findByOrganizationIdAndTaxNumber(org, tax).map(Producer::getId).ifPresent(ids::add);
        if (ids.isEmpty() && national == null && tax == null && name != null)
            producers.findAllByOrganizationIdAndNameIgnoreCase(org, name.trim()).stream().map(Producer::getId).forEach(ids::add);
        return List.copyOf(ids);
    }
    private Lookup lookup(UUID org,ImportType type,List<Map<String,String>> rows){
        Set<String> nationals=new HashSet<>(),taxes=new HashSet<>(),names=new HashSet<>(),codes=new HashSet<>(),branchCodes=new HashSet<>();
        for(Map<String,String>d:rows){add(nationals,d.get("national_id"));add(taxes,d.get("tax_number"));String name=empty(d.get("name"));if(name!=null)names.add(name.toUpperCase(Locale.ROOT));add(codes,type==ImportType.PRODUCT?d.get("code"):d.get("product_code"));add(branchCodes,d.get("branch_code"));}
        Map<String,Set<UUID>> cn=new HashMap<>(),ct=new HashMap<>(),cname=new HashMap<>(),pn=new HashMap<>(),pt=new HashMap<>(),pname=new HashMap<>();Map<String,com.halerp.backend.product.domain.Product> productMap=new HashMap<>();Map<String,List<com.halerp.backend.organization.domain.Branch>> branchMap=new HashMap<>();
        if(type==ImportType.CUSTOMER||type==ImportType.CUSTOMER_OPENING_BALANCE){if(!nationals.isEmpty())customers.findAllByOrganizationIdAndNationalIdIn(org,nationals).forEach(x->put(cn,x.getNationalId(),x.getId()));if(!taxes.isEmpty())customers.findAllByOrganizationIdAndTaxNumberIn(org,taxes).forEach(x->put(ct,x.getTaxNumber(),x.getId()));if(type==ImportType.CUSTOMER&&!names.isEmpty())customers.findAllByOrganizationIdAndUpperNameIn(org,names).forEach(x->put(cname,x.getName().toUpperCase(Locale.ROOT),x.getId()));}
        if(type==ImportType.PRODUCER||type==ImportType.PRODUCER_OPENING_BALANCE){if(!nationals.isEmpty())producers.findAllByOrganizationIdAndNationalIdIn(org,nationals).forEach(x->put(pn,x.getNationalId(),x.getId()));if(!taxes.isEmpty())producers.findAllByOrganizationIdAndTaxNumberIn(org,taxes).forEach(x->put(pt,x.getTaxNumber(),x.getId()));if(type==ImportType.PRODUCER&&!names.isEmpty())producers.findAllByOrganizationIdAndUpperNameIn(org,names).forEach(x->put(pname,x.getName().toUpperCase(Locale.ROOT),x.getId()));}
        if(!codes.isEmpty())products.findAllByOrganizationIdAndCodeIn(org,codes).forEach(x->productMap.put(x.getCode(),x));
        if(!branchCodes.isEmpty())branches.findAllByCompanyOrganizationIdAndCodeIn(org,branchCodes).forEach(x->branchMap.computeIfAbsent(x.getCode(),k->new ArrayList<>()).add(x));
        return new Lookup(cn,ct,cname,pn,pt,pname,productMap,branchMap);
    }
    private static void add(Set<String>s,String value){String v=empty(value);if(v!=null)s.add(v);}
    private static void put(Map<String,Set<UUID>>m,String key,UUID id){if(key!=null)m.computeIfAbsent(key,k->new LinkedHashSet<>()).add(id);}
    private record Lookup(Map<String,Set<UUID>>cn,Map<String,Set<UUID>>ct,Map<String,Set<UUID>>cname,Map<String,Set<UUID>>pn,Map<String,Set<UUID>>pt,Map<String,Set<UUID>>pname,Map<String,com.halerp.backend.product.domain.Product>products,Map<String,List<com.halerp.backend.organization.domain.Branch>>branches){
        List<UUID> matches(boolean customer,String national,String tax,String name){Set<UUID> ids=new LinkedHashSet<>();Map<String,Set<UUID>>n=customer?cn:pn,t=customer?ct:pt,nm=customer?cname:pname;if(national!=null)ids.addAll(n.getOrDefault(national,Set.of()));if(tax!=null)ids.addAll(t.getOrDefault(tax,Set.of()));if(ids.isEmpty()&&national==null&&tax==null&&name!=null)ids.addAll(nm.getOrDefault(name.trim().toUpperCase(Locale.ROOT),Set.of()));return List.copyOf(ids);}
    }
    private static void validateIdentifiers(String national, String tax) {
        if (national != null && !validTckn(national)) throw invalid("national_id geçerli bir 11 haneli TCKN olmalıdır.");
        if (tax != null && !validVkn(tax)) throw invalid("tax_number geçerli bir 10 haneli VKN olmalıdır.");
    }
    static boolean validTckn(String value){return InputRules.isValidTcKn(value);}
    static boolean validVkn(String value){return InputRules.isValidVkn(value);}
    private static void rejectFormulaText(Map<String, String> d, ImportType type) {
        Set<String> numeric = type == ImportType.OPENING_INVENTORY ? Set.of("quantity", "unit_cost")
                : type.requiresAdoptionDate() ? Set.of("amount") : Set.of();
        d.forEach((key, value) -> { if (!numeric.contains(key) && value != null && !value.isBlank()
                && (value.charAt(0) == '=' || value.charAt(0) == '+' || value.charAt(0) == '@' || value.charAt(0) == '\t'))
            throw invalid(key + " formül öneki içeremez."); });
    }
    public static BigDecimal money(String value, boolean allowZero) {
        BigDecimal amount = number(value, 2); if ((!allowZero && amount.signum() == 0) || amount.precision() - amount.scale() > 17) throw invalid("amount geçersiz."); return amount;
    }
    /** Unit costs use NUMERIC(19,4); never silently discard submitted cost precision. */
    public static BigDecimal unitCost(String value) {
        String raw = required(value, "unit_cost");
        if (raw.contains(",") && raw.contains(".")) throw invalid("unit_cost ondalık ayırıcı belirsiz.");
        try {
            BigDecimal cost = new BigDecimal(raw.replace(',', '.')).setScale(4, RoundingMode.UNNECESSARY);
            if (cost.signum() < 0 || cost.precision() > 19) throw invalid("unit_cost geçersiz.");
            return cost;
        } catch (NumberFormatException | ArithmeticException exception) {
            throw invalid("unit_cost en fazla dört ondalık basamak içermelidir.");
        }
    }
    public static BigDecimal number(String value, int scale) {
        String raw = required(value, "numeric value");
        if (raw.contains(",") && raw.contains(".")) throw invalid("Ondalık ayırıcı olarak yalnız virgül veya nokta kullanın.");
        try { return new BigDecimal(raw.replace(',', '.')).setScale(scale, RoundingMode.HALF_UP); }
        catch (NumberFormatException exception) { throw invalid("Sayısal değer geçersiz."); }
    }
    private static String boundedRequired(String value, String field, int max) { String v = required(value, field); if (v.length() > max) throw invalid(field + " en fazla " + max + " karakter olabilir."); return v; }
    private static void bounded(String value, String field, int max) { String v = empty(value); if (v != null && v.length() > max) throw invalid(field + " en fazla " + max + " karakter olabilir."); }
    private static String required(String value, String field) { String v = empty(value); if (v == null) throw invalid(field + " zorunludur."); return v; }
    public static String empty(String value) { return value == null || value.isBlank() ? null : value.trim(); }
    private static IllegalArgumentException invalid(String message) { return new IllegalArgumentException(message); }

    public record Validation(ImportRowResult result, ImportDecision decision, UUID matchedId, String message) {
        static Validation valid(UUID matchedId) { return new Validation(ImportRowResult.VALID, ImportDecision.CREATE_NEW, matchedId, null); }
        static Validation matched(UUID id, String message) { return new Validation(ImportRowResult.MATCHED_EXISTING, null, id, message); }
        static Validation invalid(String message) { return new Validation(ImportRowResult.INVALID, null, null, message); }
    }
}
