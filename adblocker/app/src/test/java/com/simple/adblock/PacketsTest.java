package com.simple.adblock;

import static org.junit.Assert.*;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import org.junit.Test;

public class PacketsTest {

    static byte[] dnsQuery(String name) {
        java.io.ByteArrayOutputStream b = new java.io.ByteArrayOutputStream();
        b.write(0x12); b.write(0x34); b.write(0x01); b.write(0x00); // id, RD
        b.write(0); b.write(1); for (int i = 0; i < 6; i++) b.write(0);
        for (String part : name.split("\\.")) {
            b.write(part.length());
            b.writeBytes(part.getBytes(StandardCharsets.US_ASCII));
        }
        b.write(0); b.write(0); b.write(1); b.write(0); b.write(1); // A, IN
        return b.toByteArray();
    }

    static byte[] ipUdp(byte[] dns) {
        Packets.DnsQuery q = new Packets.DnsQuery();
        q.srcIp[0] = 10; q.srcIp[1] = 111; q.srcIp[2] = (byte) 222; q.srcIp[3] = 1;
        q.dstIp[0] = 10; q.dstIp[1] = 111; q.dstIp[2] = (byte) 222; q.dstIp[3] = 2;
        // buildReply swaps src/dst, so pass a "reversed" query to build an outgoing packet.
        q.srcPort = 53; q.dstPort = 40000;
        return Packets.buildReply(q, dns, dns.length);
    }

    @Test public void parsesQuery() {
        byte[] pkt = ipUdp(dnsQuery("Ads.Example.com"));
        Packets.DnsQuery q = Packets.parse(pkt, pkt.length);
        assertNotNull(q);
        assertEquals("ads.example.com", q.queryName);
        assertEquals(40000, q.srcPort);
        assertEquals(53, q.dstPort);
        assertEquals(0, Packets.checksum(pkt, 0, 20)); // header checksum valid
    }

    @Test public void blockedResponseIsNxdomain() {
        byte[] r = Packets.blockedResponse(dnsQuery("ads.example.com"));
        assertEquals(0x12, r[0] & 0xFF);
        assertEquals(0x81, r[2] & 0xFF);
        assertEquals(3, r[3] & 0x0F);
        assertEquals("ads.example.com", Packets.readQuestionName(r));
    }

    @Test public void blocklistMatchesSubdomains() throws Exception {
        Blocklist bl = new Blocklist();
        bl.load(new ByteArrayInputStream(("# comment\n127.0.0.1 localhost\n0.0.0.0 doubleclick.net\n"
                + "googlesyndication.com\n").getBytes(StandardCharsets.UTF_8)));
        assertEquals(2, bl.size());
        assertTrue(bl.isBlocked("doubleclick.net"));
        assertTrue(bl.isBlocked("ad.g.doubleclick.net"));
        assertTrue(bl.isBlocked("pagead2.googlesyndication.com"));
        assertFalse(bl.isBlocked("example.com"));
        assertFalse(bl.isBlocked("notdoubleclick.net"));
    }
}
