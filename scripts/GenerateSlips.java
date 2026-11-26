import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

public class GenerateSlips {
    public static void main(String[] args) throws Exception {
        File outDir = new File("benchmark/images");
        outDir.mkdirs();

        File assetsDir = new File("app/src/main/assets/benchmark/images");
        assetsDir.mkdirs();

        File assetsGtDir = new File("app/src/main/assets/benchmark/ground_truth");
        assetsGtDir.mkdirs();

        // Copy ground_truth.csv to assets as well so the app can self-bootstrap
        File gtSrc = new File("benchmark/ground_truth/ground_truth.csv");
        File gtDst = new File(assetsGtDir, "ground_truth.csv");
        java.nio.file.Files.copy(gtSrc.toPath(), gtDst.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);

        Font thaiFontRegular;
        Font thaiFontBold;
        Font thaiFontLarge;

        try {
            Font baseFont = Font.createFont(Font.TRUETYPE_FONT, new File("/System/Library/Fonts/Supplemental/Thonburi.ttc"));
            thaiFontRegular = baseFont.deriveFont(Font.PLAIN, 24f);
            thaiFontBold = baseFont.deriveFont(Font.BOLD, 26f);
            thaiFontLarge = baseFont.deriveFont(Font.BOLD, 38f);
        } catch (Exception e) {
            System.out.println("Falling back to system SansSerif font: " + e.getMessage());
            thaiFontRegular = new Font(Font.SANS_SERIF, Font.PLAIN, 24);
            thaiFontBold = new Font(Font.SANS_SERIF, Font.BOLD, 26);
            thaiFontLarge = new Font(Font.SANS_SERIF, Font.BOLD, 38);
        }

        // Slip 1: Kasikornbank (KBank Green Theme)
        generateSlip(
            new File(outDir, "slip_001.jpg"),
            new File(assetsDir, "slip_001.jpg"),
            new Color(0x13, 0x80, 0x5D), // KBank Green
            "ธนาคารกสิกรไทย",
            "โอนเงินสำเร็จ",
            "25 พ.ย. 2567 14:32 น.",
            "นาย สมชาย ใจดี",
            "ธ.กสิกรไทย xxx-x-x1234-x",
            "นาย วิชัย มั่นคง",
            "พร้อมเพย์ 081-xxx-5678",
            "1,500.00",
            "0.00",
            "014329143209876543",
            thaiFontRegular, thaiFontBold, thaiFontLarge
        );

        // Slip 2: Siam Commercial Bank (SCB Purple Theme)
        generateSlip(
            new File(outDir, "slip_002.jpg"),
            new File(assetsDir, "slip_002.jpg"),
            new Color(0x4E, 0x2A, 0x84), // SCB Purple
            "ธนาคารไทยพาณิชย์",
            "รายการสำเร็จ",
            "26 พ.ย. 2567 09:15 น.",
            "น.ส. อารียา รักเรียน",
            "ไทยพาณิชย์ xxx-x-x5678-x",
            "บจก. สยามเทรดดิ้ง",
            "ธ.กสิกรไทย xxx-x-x9988-x",
            "2,850.75",
            "0.00",
            "202411269876543210",
            thaiFontRegular, thaiFontBold, thaiFontLarge
        );

        // Slip 3: Krungthai Bank (KTB Blue Theme)
        generateSlip(
            new File(outDir, "slip_003.jpg"),
            new File(assetsDir, "slip_003.jpg"),
            new Color(0x1B, 0x75, 0xBB), // KTB Blue
            "ธนาคารกรุงไทย",
            "โอนเงินสำเร็จ",
            "26 พ.ย. 2567 18:40 น.",
            "นาย ประเสริฐ ยิ่งยง",
            "ธ.กรุงไทย xxx-x-x3344-x",
            "น.ส. กานดา สดใส",
            "พร้อมเพย์ 1-1004-xxxxx-01-2",
            "420.00",
            "0.00",
            "KTB2024112618400012",
            thaiFontRegular, thaiFontBold, thaiFontLarge
        );

        System.out.println("Generated all 3 benchmark slip images successfully!");
    }

    private static void generateSlip(
        File outFile1,
        File outFile2,
        Color headerColor,
        String bankName,
        String statusTitle,
        String dateTime,
        String senderName,
        String senderAccount,
        String recipientName,
        String recipientAccount,
        String amount,
        String fee,
        String refNo,
        Font regular,
        Font bold,
        Font large
    ) throws Exception {
        int width = 720;
        int height = 1080;
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();

        // Rendering hints for crisp text
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);

        // Background
        g.setColor(new Color(248, 249, 250));
        g.fillRect(0, 0, width, height);

        // Header Card / Top Bar
        g.setColor(headerColor);
        g.fillRect(0, 0, width, 140);

        // Header Title
        g.setColor(Color.WHITE);
        g.setFont(bold.deriveFont(Font.BOLD, 30f));
        g.drawString(bankName, 40, 60);

        g.setFont(regular.deriveFont(Font.PLAIN, 22f));
        g.drawString("e-Slip (สลิปการโอนเงิน)", 40, 100);

        // Status Card
        int cardY = 170;
        g.setColor(Color.WHITE);
        g.fillRoundRect(30, cardY, width - 60, 840, 24, 24);
        g.setColor(new Color(225, 230, 235));
        g.drawRoundRect(30, cardY, width - 60, 840, 24, 24);

        // Success Checkmark Circle
        int circleX = width / 2;
        int circleY = cardY + 60;
        g.setColor(new Color(46, 175, 80));
        g.fillOval(circleX - 30, circleY - 30, 60, 60);
        g.setColor(Color.WHITE);
        g.setStroke(new BasicStroke(4));
        g.drawLine(circleX - 12, circleY, circleX - 4, circleY + 10);
        g.drawLine(circleX - 4, circleY + 10, circleX + 14, circleY - 8);

        // Status Text & Date
        g.setColor(new Color(30, 40, 50));
        g.setFont(large.deriveFont(Font.BOLD, 32f));
        FontMetrics fm = g.getFontMetrics();
        int titleW = fm.stringWidth(statusTitle);
        g.drawString(statusTitle, (width - titleW) / 2, circleY + 65);

        g.setFont(regular.deriveFont(Font.PLAIN, 20f));
        g.setColor(new Color(110, 120, 130));
        fm = g.getFontMetrics();
        int dateW = fm.stringWidth(dateTime);
        g.drawString(dateTime, (width - dateW) / 2, circleY + 98);

        // Separator line
        int lineY = circleY + 125;
        g.setColor(new Color(235, 238, 242));
        g.drawLine(60, lineY, width - 60, lineY);

        int curY = lineY + 45;

        // From (Sender)
        g.setFont(regular.deriveFont(Font.PLAIN, 20f));
        g.setColor(new Color(120, 130, 140));
        g.drawString("จาก (From)", 60, curY);

        curY += 32;
        g.setFont(bold.deriveFont(Font.BOLD, 24f));
        g.setColor(new Color(30, 40, 50));
        g.drawString(senderName, 60, curY);

        curY += 28;
        g.setFont(regular.deriveFont(Font.PLAIN, 20f));
        g.setColor(new Color(100, 110, 120));
        g.drawString(senderAccount, 60, curY);

        curY += 45;

        // To (Recipient)
        g.setFont(regular.deriveFont(Font.PLAIN, 20f));
        g.setColor(new Color(120, 130, 140));
        g.drawString("ไปยัง (To)", 60, curY);

        curY += 32;
        g.setFont(bold.deriveFont(Font.BOLD, 24f));
        g.setColor(new Color(30, 40, 50));
        g.drawString(recipientName, 60, curY);

        curY += 28;
        g.setFont(regular.deriveFont(Font.PLAIN, 20f));
        g.setColor(new Color(100, 110, 120));
        g.drawString(recipientAccount, 60, curY);

        curY += 40;
        // Separator line
        g.setColor(new Color(235, 238, 242));
        g.drawLine(60, curY, width - 60, curY);

        curY += 45;

        // Amount Box
        g.setFont(regular.deriveFont(Font.PLAIN, 22f));
        g.setColor(new Color(100, 110, 120));
        g.drawString("จำนวนเงิน (Amount):", 60, curY);

        g.setFont(large.deriveFont(Font.BOLD, 36f));
        g.setColor(headerColor);
        String amountText = amount + " บาท";
        int amtW = g.getFontMetrics().stringWidth(amountText);
        g.drawString(amountText, width - 60 - amtW, curY);

        curY += 40;

        // Fee
        g.setFont(regular.deriveFont(Font.PLAIN, 20f));
        g.setColor(new Color(100, 110, 120));
        g.drawString("ค่าธรรมเนียม (Fee):", 60, curY);

        g.setFont(bold.deriveFont(Font.BOLD, 22f));
        g.setColor(new Color(40, 50, 60));
        String feeText = fee + " บาท";
        int feeW = g.getFontMetrics().stringWidth(feeText);
        g.drawString(feeText, width - 60 - feeW, curY);

        curY += 45;
        // Separator line
        g.setColor(new Color(235, 238, 242));
        g.drawLine(60, curY, width - 60, curY);

        curY += 40;

        // Reference / Transaction ID
        g.setFont(regular.deriveFont(Font.PLAIN, 18f));
        g.setColor(new Color(120, 130, 140));
        g.drawString("เลขที่รายการ / Ref No.:", 60, curY);

        curY += 28;
        g.setFont(bold.deriveFont(Font.BOLD, 20f));
        g.setColor(new Color(60, 70, 80));
        g.drawString(refNo, 60, curY);

        // QR Code Placeholder Box at bottom
        curY += 45;
        int qrSize = 90;
        int qrX = (width - qrSize) / 2;
        g.setColor(new Color(240, 243, 246));
        g.fillRect(qrX, curY, qrSize, qrSize);
        g.setColor(new Color(180, 190, 200));
        g.drawRect(qrX, curY, qrSize, qrSize);
        // Draw miniature QR pattern
        g.setColor(new Color(40, 50, 60));
        g.fillRect(qrX + 10, curY + 10, 22, 22);
        g.fillRect(qrX + 58, curY + 10, 22, 22);
        g.fillRect(qrX + 10, curY + 58, 22, 22);
        g.fillRect(qrX + 38, curY + 38, 14, 14);

        g.dispose();

        ImageIO.write(image, "jpg", outFile1);
        ImageIO.write(image, "jpg", outFile2);
    }
}
