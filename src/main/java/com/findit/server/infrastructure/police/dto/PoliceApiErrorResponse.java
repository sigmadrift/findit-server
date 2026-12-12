package com.findit.server.infrastructure.police.dto;

import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlElement;
import jakarta.xml.bind.annotation.XmlRootElement;

/**
 * 공공데이터포털 게이트웨이가 요청을 거부할 때 주는 응답. 정상 응답과 루트가 다르다.
 * <pre>{@code
 * <OpenAPI_ServiceResponse><cmmMsgHeader>
 *   <errMsg>SERVICE_KEY_IS_NOT_REGISTERED_ERROR</errMsg><returnAuthMsg>..</returnAuthMsg><returnReasonCode>30</returnReasonCode>
 * </cmmMsgHeader></OpenAPI_ServiceResponse>
 * }</pre>
 */
@XmlRootElement(name = "OpenAPI_ServiceResponse")
@XmlAccessorType(XmlAccessType.FIELD)
public class PoliceApiErrorResponse {

    @XmlElement(name = "cmmMsgHeader")
    private CmmMsgHeader header;

    public String describe() {
        if (header == null) {
            return "사유 없음";
        }
        return header.errMsg + " (returnReasonCode=" + header.returnReasonCode + ", " + header.returnAuthMsg + ")";
    }

    @XmlAccessorType(XmlAccessType.FIELD)
    static class CmmMsgHeader {
        @XmlElement(name = "errMsg")
        private String errMsg;

        @XmlElement(name = "returnAuthMsg")
        private String returnAuthMsg;

        @XmlElement(name = "returnReasonCode")
        private String returnReasonCode;
    }
}
