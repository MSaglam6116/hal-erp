package com.halerp.backend.hks.integration.contract;

public enum HksService {
    BILDIRIM("https://ws.gtb.gov.tr:8443/HKSBildirimService",
            "http://www.gtb.gov.tr//WebServices/IBildirimService/",
            "http://schemas.datacontract.org/2004/07/GTB.HKS.Bildirim.ServiceContract"),
    GENEL("https://ws.gtb.gov.tr:8443/HKSGenelService",
            "http://www.gtb.gov.tr//WebServices/IGenelService/",
            "http://schemas.datacontract.org/2004/07/GTB.HKS.Genel.ServiceContract"),
    URUN("https://ws.gtb.gov.tr:8443/HKSUrunService",
            "http://www.gtb.gov.tr//WebServices/IUrunService/",
            "http://schemas.datacontract.org/2004/07/GTB.HKS.Urun.ServiceContract");

    public static final String WEB_SERVICES_NAMESPACE = "http://www.gtb.gov.tr//WebServices";
    private final String defaultEndpoint;
    private final String actionPrefix;
    private final String contractNamespace;

    HksService(String defaultEndpoint, String actionPrefix, String contractNamespace) {
        this.defaultEndpoint = defaultEndpoint;
        this.actionPrefix = actionPrefix;
        this.contractNamespace = contractNamespace;
    }

    public String defaultEndpoint() { return defaultEndpoint; }
    public String action(String operationName) { return actionPrefix + operationName; }
    public String contractNamespace() { return contractNamespace; }
}
