package com.halerp.backend.einvoice.integration.soap;

import org.springframework.stereotype.Component;

@Component
public class IzibizSoapClient {
    private final IzibizTransportProperties properties;
    private final IzibizTransport transport;
    private final IzibizSoapEnvelopeWriter writer = new IzibizSoapEnvelopeWriter();
    private final IzibizSoapResponseParser parser = new IzibizSoapResponseParser();

    public IzibizSoapClient(IzibizTransportProperties properties, IzibizTransport transport) {
        this.properties = properties;
        this.transport = transport;
    }

    public IzibizLoginResult login(String username, String password) {
        byte[] request = writer.writeLogin(properties.getApplicationName(), username, password);
        return parser.parseLogin(send(IzibizService.AUTHENTICATION, request));
    }

    public IzibizSendInvoiceResult sendInvoice(String sessionId, String senderVkn, String senderAlias,
                                               String receiverVkn, String receiverAlias,
                                               String invoiceId, String invoiceUuid, byte[] content) {
        byte[] request = writer.writeSendInvoice(sessionId, properties.getApplicationName(), senderVkn, senderAlias,
                receiverVkn, receiverAlias, invoiceId, invoiceUuid, content);
        return parser.parseSendInvoice(send(IzibizService.EINVOICE, request));
    }

    public IzibizInvoiceStatusResult getInvoiceStatus(String sessionId, String invoiceId, String invoiceUuid) {
        byte[] request = writer.writeGetInvoiceStatus(sessionId, properties.getApplicationName(), invoiceId, invoiceUuid);
        return parser.parseGetInvoiceStatus(send(IzibizService.EINVOICE, request));
    }

    public IzibizInvoiceResult getInvoice(String sessionId, String invoiceId, String invoiceUuid) {
        byte[] request = writer.writeGetInvoice(sessionId, properties.getApplicationName(), invoiceId, invoiceUuid);
        return parser.parseGetInvoice(send(IzibizService.EINVOICE, request));
    }

    public IzibizCheckUserResult checkUser(String sessionId, String vkn) {
        byte[] request = writer.writeCheckUser(sessionId, properties.getApplicationName(), vkn);
        return parser.parseCheckUser(send(IzibizService.EINVOICE, request));
    }

    public IzibizArchiveSendResult sendArchiveInvoice(String sessionId, byte[] content) {
        byte[] request = writer.writeArchiveInvoiceExtended(sessionId, properties.getApplicationName(), content);
        return parser.parseArchiveInvoiceExtended(send(IzibizService.EARCHIVE, request));
    }

    public IzibizArchiveStatusResult getEArchiveInvoiceStatus(String sessionId, String invoiceUuid) {
        byte[] request = writer.writeGetEArchiveInvoiceStatus(sessionId, properties.getApplicationName(), invoiceUuid);
        return parser.parseGetEArchiveInvoiceStatus(send(IzibizService.EARCHIVE, request));
    }

    public void cancelEArchiveInvoice(String sessionId, String invoiceUuid, String invoiceId, String reason) {
        byte[] request = writer.writeCancelEArchiveInvoice(sessionId, properties.getApplicationName(),
                invoiceUuid, invoiceId, reason);
        parser.parseCancelEArchiveInvoice(send(IzibizService.EARCHIVE, request));
    }

    private byte[] send(IzibizService service, byte[] envelope) {
        try {
            IzibizTransportResponse response = transport.send(service, envelope);
            if (response.statusCode() == 401 || response.statusCode() == 403) {
                throw new IzibizIntegrationException(IzibizFailureCategory.AUTHENTICATION_FAILURE,
                        "Izibiz rejected the request authentication");
            }
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new IzibizIntegrationException(IzibizFailureCategory.HTTP_ERROR,
                        "Izibiz returned HTTP status " + response.statusCode());
            }
            return response.body();
        } finally {
            java.util.Arrays.fill(envelope, (byte) 0);
        }
    }
}
