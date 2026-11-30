package com.simple.adblock;

/**
 * Minimal IPv4 / UDP / DNS helpers. Pure Java (no Android APIs) so it can be unit tested.
 */
public final class Packets {
    private Packets() {}

    /** Parsed view of an IPv4/UDP packet carrying a DNS query. */
    public static final class DnsQuery {
        public final byte[] srcIp = new byte[4];
        public final byte[] dstIp = new byte[4];
        public int srcPort;
        public int dstPort;
        public byte[] dnsPayload;
        public String queryName;
    }

    /** Returns null if the packet is not an IPv4 UDP packet to port 53 with a parsable question. */
    public static DnsQuery parse(byte[] pkt, int len) {
        if (len < 20) return null;
        int version = (pkt[0] >> 4) & 0xF;
        if (version != 4) return null;
        int ihl = (pkt[0] & 0xF) * 4;
        int protocol = pkt[9] & 0xFF;
        if (protocol != 17 || len < ihl + 8) return null;
        int totalLen = u16(pkt, 2);
        if (totalLen > len || totalLen < ihl + 8) return null;

        DnsQuery q = new DnsQuery();
        System.arraycopy(pkt, 12, q.srcIp, 0, 4);
        System.arraycopy(pkt, 16, q.dstIp, 0, 4);
        q.srcPort = u16(pkt, ihl);
        q.dstPort = u16(pkt, ihl + 2);
        if (q.dstPort != 53) return null;

        int udpLen = u16(pkt, ihl + 4);
        int payloadLen = Math.min(udpLen - 8, totalLen - ihl - 8);
        if (payloadLen < 12) return null;
        q.dnsPayload = new byte[payloadLen];
        System.arraycopy(pkt, ihl + 8, q.dnsPayload, 0, payloadLen);
        q.queryName = readQuestionName(q.dnsPayload);
        return q.queryName == null ? null : q;
    }

    /** Reads the first question name (lower-cased, no trailing dot) from a DNS message. */
    public static String readQuestionName(byte[] dns) {
        if (dns.length < 12 || u16(dns, 4) < 1) return null;
        StringBuilder sb = new StringBuilder();
        int i = 12;
        while (i < dns.length) {
            int l = dns[i] & 0xFF;
            if (l == 0) return sb.toString().toLowerCase();
            if ((l & 0xC0) != 0 || i + 1 + l > dns.length) return null; // no compression in questions
            if (sb.length() > 0) sb.append('.');
            for (int j = 0; j < l; j++) sb.append((char) (dns[i + 1 + j] & 0xFF));
            i += 1 + l;
        }
        return null;
    }

    /**
     * Builds a "blocked" DNS answer: same ID and question, QR=1, RA=1, RCODE=NXDOMAIN.
     */
    public static byte[] blockedResponse(byte[] query) {
        int qEnd = 12;
        while (qEnd < query.length && query[qEnd] != 0) qEnd += 1 + (query[qEnd] & 0xFF);
        qEnd += 1 + 4; // zero byte + QTYPE + QCLASS
        qEnd = Math.min(qEnd, query.length);
        byte[] r = new byte[qEnd];
        System.arraycopy(query, 0, r, 0, qEnd);
        r[2] = (byte) (0x80 | (query[2] & 0x01)); // QR=1, keep RD
        r[3] = (byte) 0x83;                         // RA=1, RCODE=3 (NXDOMAIN)
        r[4] = 0; r[5] = 1;                         // QDCOUNT=1
        r[6] = r[7] = r[8] = r[9] = r[10] = r[11] = 0;
        return r;
    }

    /** Wraps a DNS reply into an IPv4/UDP packet going back to the original asker. */
    public static byte[] buildReply(DnsQuery q, byte[] dns, int dnsLen) {
        int total = 20 + 8 + dnsLen;
        byte[] p = new byte[total];
        p[0] = 0x45;
        p[2] = (byte) (total >> 8); p[3] = (byte) total;
        p[8] = 64;   // TTL
        p[9] = 17;   // UDP
        System.arraycopy(q.dstIp, 0, p, 12, 4); // swap: reply comes from the DNS server
        System.arraycopy(q.srcIp, 0, p, 16, 4);
        int cs = checksum(p, 0, 20);
        p[10] = (byte) (cs >> 8); p[11] = (byte) cs;

        p[20] = (byte) (q.dstPort >> 8); p[21] = (byte) q.dstPort;
        p[22] = (byte) (q.srcPort >> 8); p[23] = (byte) q.srcPort;
        int udpLen = 8 + dnsLen;
        p[24] = (byte) (udpLen >> 8); p[25] = (byte) udpLen;
        // UDP checksum 0 = "not computed", which is valid for IPv4.
        System.arraycopy(dns, 0, p, 28, dnsLen);
        return p;
    }

    static int checksum(byte[] b, int off, int len) {
        long sum = 0;
        for (int i = off; i < off + len - 1; i += 2) sum += u16(b, i);
        if ((len & 1) == 1) sum += (b[off + len - 1] & 0xFF) << 8;
        while ((sum >> 16) != 0) sum = (sum & 0xFFFF) + (sum >> 16);
        return (int) (~sum & 0xFFFF);
    }

    static int u16(byte[] b, int i) {
        return ((b[i] & 0xFF) << 8) | (b[i + 1] & 0xFF);
    }
}
