import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.image.BufferedImage;
import java.io.File;

import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;
import java.util.Queue;

import javax.imageio.ImageIO;

public class Onclass_JAVA_0324 {

    // ===== 參數 =====
    static final int MIN_AREA = 80;
    static final int MAX_AREA = 5000;

    static final double MIN_DENSITY = 0.293;
    static final double MAX_ASPECT = 3.0;

    static final int MERGE_DISTANCE = 30;

    public static void main(String[] args) {
        try {
            BufferedImage img = ImageIO.read(new File("0001.jpg"));
            int w = img.getWidth();
            int h = img.getHeight();

            // ===== 1. HSV 篩選 =====
            boolean[][] mask = new boolean[h][w];

            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    Color c = new Color(img.getRGB(x, y));
                    float[] hsv = Color.RGBtoHSB(c.getRed(), c.getGreen(), c.getBlue(), null);

                    float hue = hsv[0] * 360;
                    float sat = hsv[1];
                    float val = hsv[2];

                    if ((hue > 300 || hue < 20) && sat > 0.3 && val > 0.2 && val < 0.9) {
                        mask[y][x] = true;
                    }
                }
            }

            // ===== 2. Morphology（closing）=====
            mask = dilate(mask, w, h);
            mask = erode(mask, w, h);

            // ===== 3. Connected Components =====
            boolean[][] visited = new boolean[h][w];
            List<Component> comps = new ArrayList<>();

            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    if (mask[y][x] && !visited[y][x]) {
                        Component c = bfs(mask, visited, x, y, w, h);
                        comps.add(c);
                    }
                }
            }

            // ===== 4. 過濾 =====
            List<Point> centers = new ArrayList<>();

            for (Component c : comps) {
                int area = c.points.size();
                if (area < MIN_AREA || area > MAX_AREA) continue;

                int width = c.maxX - c.minX + 1;
                int height = c.maxY - c.minY + 1;

                double density = (double) area / (width * height);
                double aspect = (double) width / height;

                if (density < MIN_DENSITY) continue;
                if (aspect > MAX_ASPECT || aspect < 1.0 / MAX_ASPECT) continue;

                centers.add(c.getCenter());
            }

            // ===== 5. 合併中心 =====
            centers = mergeCenters(centers);

            System.out.println("最終預測數量: " + centers.size());

            // ===== 6. 畫圖 =====
            draw(img, centers, "result_final.jpg");

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    // ===== Component 類 =====
    static class Component {
        List<Point> points = new ArrayList<>();
        int minX = Integer.MAX_VALUE, maxX = 0;
        int minY = Integer.MAX_VALUE, maxY = 0;

        void add(Point p) {
            points.add(p);
            minX = Math.min(minX, p.x);
            maxX = Math.max(maxX, p.x);
            minY = Math.min(minY, p.y);
            maxY = Math.max(maxY, p.y);
        }

        Point getCenter() {
            int sx = 0, sy = 0;
            for (Point p : points) {
                sx += p.x;
                sy += p.y;
            }
            return new Point(sx / points.size(), sy / points.size());
        }
    }

    // ===== BFS =====
    static Component bfs(boolean[][] mask, boolean[][] visited, int sx, int sy, int w, int h) {
        Component comp = new Component();
        Queue<Point> q = new LinkedList<>();

        q.add(new Point(sx, sy));
        visited[sy][sx] = true;

        int[] dx = {-1, 1, 0, 0};
        int[] dy = {0, 0, -1, 1}; // 已修正

        while (!q.isEmpty()) {
            Point p = q.poll();
            comp.add(p);

            for (int i = 0; i < 4; i++) {
                int nx = p.x + dx[i];
                int ny = p.y + dy[i];

                if (nx >= 0 && ny >= 0 && nx < w && ny < h) {
                    if (mask[ny][nx] && !visited[ny][nx]) {
                        visited[ny][nx] = true;
                        q.add(new Point(nx, ny));
                    }
                }
            }
        }
        return comp;
    }

    // ===== Morphology =====
    static boolean[][] dilate(boolean[][] mask, int w, int h) {
        boolean[][] out = new boolean[h][w];

        for (int y = 1; y < h - 1; y++) {
            for (int x = 1; x < w - 1; x++) {
                if (mask[y][x]) {
                    for (int dy = -1; dy <= 1; dy++) {
                        for (int dx = -1; dx <= 1; dx++) {
                            out[y + dy][x + dx] = true;
                        }
                    }
                }
            }
        }
        return out;
    }

    static boolean[][] erode(boolean[][] mask, int w, int h) {
        boolean[][] out = new boolean[h][w];

        for (int y = 1; y < h - 1; y++) {
            for (int x = 1; x < w - 1; x++) {
                boolean keep = true;

                for (int dy = -1; dy <= 1; dy++) {
                    for (int dx = -1; dx <= 1; dx++) {
                        if (!mask[y + dy][x + dx]) {
                            keep = false;
                        }
                    }
                }

                if (keep) out[y][x] = true;
            }
        }
        return out;
    }

    // ===== 合併中心 =====
    static List<Point> mergeCenters(List<Point> input) {
        List<Point> result = new ArrayList<>();
        boolean[] used = new boolean[input.size()];

        for (int i = 0; i < input.size(); i++) {
            if (used[i]) continue;

            Point a = input.get(i);
            int sx = a.x, sy = a.y, count = 1;

            for (int j = i + 1; j < input.size(); j++) {
                if (used[j]) continue;

                Point b = input.get(j);
                if (a.distance(b) < MERGE_DISTANCE) {
                    sx += b.x;
                    sy += b.y;
                    count++;
                    used[j] = true;
                }
            }

            result.add(new Point(sx / count, sy / count));
        }

        return result;
    }

    // ===== 畫圖 =====
    static void draw(BufferedImage img, List<Point> centers, String name) throws Exception {
        BufferedImage out = new BufferedImage(img.getWidth(), img.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = out.createGraphics();
        g.drawImage(img, 0, 0, null);

        g.setColor(Color.RED);
        for (Point p : centers) {
            int r = 15;
            g.drawOval(p.x - r, p.y - r, r * 2, r * 2);
        }

        g.dispose();
        ImageIO.write(out, "jpg", new File(name));
    }
}
