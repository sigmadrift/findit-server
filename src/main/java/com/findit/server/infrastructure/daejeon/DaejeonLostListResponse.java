package com.findit.server.infrastructure.daejeon;

import com.findit.server.infrastructure.datagokr.DataGoKrResponse;
import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlElement;
import jakarta.xml.bind.annotation.XmlElementWrapper;
import jakarta.xml.bind.annotation.XmlRootElement;
import java.util.List;

/**
 * 대전교통공사 getLostList 응답. 페이지와 totalCount 가 없고 기간 안의 전부를 준다. 물품 ID 필드도 없다.
 * <pre>{@code
 * <response><header><resultCode>00</resultCode>..</header><body><items><item>
 *   <comments/><keepingplace/><lostimage/><name/><pickupdate>2026-12-11</pickupdate><pickupplace/><registerdate/><status/>
 * </item></items></body></response>
 * }</pre>
 */
@XmlRootElement(name = "response")
@XmlAccessorType(XmlAccessType.FIELD)
public class DaejeonLostListResponse implements DataGoKrResponse {

    @XmlElement(name = "header")
    private Header header;

    @XmlElement(name = "body")
    private Body body;

    @Override
    public String getResultCode() {
        return header != null ? header.resultCode : null;
    }

    @Override
    public String getResultMsg() {
        return header != null ? header.resultMsg : null;
    }

    List<Item> items() {
        return body != null && body.items != null ? body.items : List.of();
    }

    @XmlAccessorType(XmlAccessType.FIELD)
    static class Header {
        @XmlElement(name = "resultCode")
        private String resultCode;

        @XmlElement(name = "resultMsg")
        private String resultMsg;
    }

    @XmlAccessorType(XmlAccessType.FIELD)
    static class Body {
        @XmlElementWrapper(name = "items")
        @XmlElement(name = "item")
        private List<Item> items;
    }

    /** 원본 한 건. lostimage 는 늘 "No Image"라 받지 않는다. */
    @XmlAccessorType(XmlAccessType.FIELD)
    static class Item {
        String name;
        String comments;
        String keepingplace;
        String pickupplace;
        String pickupdate;
        String registerdate;
        String status;
    }
}
