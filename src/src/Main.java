import javax.swing.*;
import javax.swing.border.*;
import java.awt.*;
import java.util.*;
import java.util.List;
import java.util.concurrent.*;
import javax.swing.Timer;

public class Main {


    public static double exactSolution(double x) {
        return 5.0 + 0.5 * Math.sin(x) + 0.5 * Math.cos(x) - 4.5 * Math.exp(-x);
    }

    public static double f(double x, double y) {
        return Math.cos(x) - y + 5;
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            try {
                UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            } catch (Exception e) {
                e.printStackTrace();
            }
            JFrame frame = new ODESolverFrame();
            frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            frame.setVisible(true);
        });
    }
}

// Класс для хранения точек
class Point2D {
    double x;
    double y;

    Point2D(double x, double y) {
        this.x = x;
        this.y = y;
    }
}

// Класс для отображения графиков
class PlotPanel extends JPanel {
    private static final int MARGIN = 70;
    private List<PlotSeries> series = new ArrayList<>();
    private double minX, maxX, minY, maxY;
    private Rectangle clipBounds;

    public PlotPanel() {
        setBackground(Color.WHITE);
        setBorder(BorderFactory.createTitledBorder("График численного решения"));
        setPreferredSize(new Dimension(800, 600));
    }

    public void addSeries(String name, List<Point2D> points, Color color, float strokeWidth) {
        PlotSeries s = new PlotSeries(name, new ArrayList<>(points), color, strokeWidth);
        series.add(s);
        updateBounds();
        repaint();
    }

    public void clear() {
        series.clear();
        repaint();
    }

    public void removeSeries(String name) {
        series.removeIf(s -> s.name.equals(name));
        updateBounds();
        repaint();
    }

    private void updateBounds() {
        if (series.isEmpty()) return;

        minX = Double.POSITIVE_INFINITY;
        maxX = Double.NEGATIVE_INFINITY;
        minY = Double.POSITIVE_INFINITY;
        maxY = Double.NEGATIVE_INFINITY;

        for (PlotSeries s : series) {
            for (Point2D p : s.points) {
                minX = Math.min(minX, p.x);
                maxX = Math.max(maxX, p.x);
                minY = Math.min(minY, p.y);
                maxY = Math.max(maxY, p.y);
            }
        }

        double xRange = maxX - minX;
        double yRange = maxY - minY;
        if (xRange < 1e-10) xRange = 1;
        if (yRange < 1e-10) yRange = 1;
        minX -= xRange * 0.05;
        maxX += xRange * 0.05;
        minY -= yRange * 0.05;
        maxY += yRange * 0.05;
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2d = (Graphics2D) g;
        g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2d.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);

        if (series.isEmpty()) {
            g2d.setColor(Color.GRAY);
            FontMetrics fm = g2d.getFontMetrics();
            String msg = "Нажмите 'Решить' для построения графика";
            int x = (getWidth() - fm.stringWidth(msg)) / 2;
            int y = getHeight() / 2;
            g2d.drawString(msg, x, y);
            return;
        }

        clipBounds = g2d.getClipBounds();
        int width = getWidth();
        int height = getHeight();

        drawGrid(g2d, width, height);
        drawAxes(g2d, width, height);

        for (PlotSeries s : series) {
            drawSeries(g2d, s, width, height);
        }

        drawLegend(g2d, width);
    }

    private void drawGrid(Graphics2D g2d, int width, int height) {
        g2d.setColor(new Color(230, 230, 230));
        g2d.setStroke(new BasicStroke(0.5f));

        int numVerticalLines = 12;
        for (int i = 0; i <= numVerticalLines; i++) {
            double x = minX + i * (maxX - minX) / numVerticalLines;
            int screenX = mapX(x, width);
            g2d.drawLine(screenX, MARGIN, screenX, height - MARGIN);
        }

        int numHorizontalLines = 10;
        for (int i = 0; i <= numHorizontalLines; i++) {
            double y = minY + i * (maxY - minY) / numHorizontalLines;
            int screenY = mapY(y, height);
            g2d.drawLine(MARGIN, screenY, width - MARGIN, screenY);
        }
    }

    private void drawAxes(Graphics2D g2d, int width, int height) {
        g2d.setColor(Color.BLACK);
        g2d.setStroke(new BasicStroke(1.5f));

        int x0 = mapX(0, width);
        int y0 = mapY(0, height);

        g2d.drawLine(MARGIN, y0, width - MARGIN, y0);
        g2d.drawLine(x0, MARGIN, x0, height - MARGIN);

        g2d.setFont(new Font("Arial", Font.BOLD, 14));
        g2d.drawString("x", width - MARGIN + 10, y0 + 5);
        g2d.drawString("y", x0 + 5, MARGIN - 10);

        g2d.setFont(new Font("Arial", Font.PLAIN, 11));

        int xStep = Math.max(1, (int) ((maxX - minX) / 8));
        for (int x = (int) Math.ceil(minX); x <= maxX; x += xStep) {
            int screenX = mapX(x, width);
            if (screenX >= MARGIN && screenX <= width - MARGIN) {
                g2d.drawLine(screenX, y0 - 5, screenX, y0 + 5);
                g2d.drawString(String.valueOf(x), screenX - 8, y0 + 18);
            }
        }

        int yStep = Math.max(1, (int) ((maxY - minY) / 8));
        for (int y = (int) Math.ceil(minY); y <= maxY; y += yStep) {
            int screenY = mapY(y, height);
            if (screenY >= MARGIN && screenY <= height - MARGIN) {
                g2d.drawLine(x0 - 5, screenY, x0 + 5, screenY);
                g2d.drawString(String.valueOf(y), x0 - 30, screenY + 5);
            }
        }
    }

    private void drawSeries(Graphics2D g2d, PlotSeries s, int width, int height) {
        if (s.points.size() < 2) return;

        g2d.setColor(s.color);
        g2d.setStroke(new BasicStroke(s.strokeWidth));

        for (int i = 0; i < s.points.size() - 1; i++) {
            Point2D p1 = s.points.get(i);
            Point2D p2 = s.points.get(i + 1);
            int x1 = mapX(p1.x, width);
            int y1 = mapY(p1.y, height);
            int x2 = mapX(p2.x, width);
            int y2 = mapY(p2.y, height);

            if (clipBounds != null) {
                if ((x1 < clipBounds.x - 100 && x2 < clipBounds.x - 100) ||
                        (x1 > clipBounds.x + clipBounds.width + 100 && x2 > clipBounds.x + clipBounds.width + 100)) {
                    continue;
                }
            }
            g2d.drawLine(x1, y1, x2, y2);
        }
    }

    private void drawLegend(Graphics2D g2d, int width) {
        int legendX = width - 200;
        int legendY = 20;
        int lineHeight = 22;

        g2d.setColor(new Color(255, 255, 255, 200));
        g2d.fillRoundRect(legendX - 10, legendY - 5, 190, series.size() * lineHeight + 10, 10, 10);
        g2d.setColor(Color.BLACK);
        g2d.drawRoundRect(legendX - 10, legendY - 5, 190, series.size() * lineHeight + 10, 10, 10);

        for (int i = 0; i < series.size(); i++) {
            PlotSeries s = series.get(i);
            int y = legendY + i * lineHeight;

            g2d.setColor(s.color);
            g2d.setStroke(new BasicStroke(s.strokeWidth));
            g2d.drawLine(legendX, y + 8, legendX + 30, y + 8);

            g2d.setColor(Color.BLACK);
            g2d.setFont(new Font("Arial", Font.PLAIN, 11));
            g2d.drawString(s.name, legendX + 40, y + 13);
        }
    }

    private int mapX(double x, int width) {
        return MARGIN + (int) ((x - minX) / (maxX - minX) * (width - 2 * MARGIN));
    }

    private int mapY(double y, int height) {
        return height - MARGIN - (int) ((y - minY) / (maxY - minY) * (height - 2 * MARGIN));
    }

    class PlotSeries {
        String name;
        List<Point2D> points;
        Color color;
        float strokeWidth;

        PlotSeries(String name, List<Point2D> points, Color color, float strokeWidth) {
            this.name = name;
            this.points = points;
            this.color = color;
            this.strokeWidth = strokeWidth;
        }
    }
}

// Главное окно приложения
class ODESolverFrame extends JFrame {
    private static final int WIDTH = 1400;
    private static final int HEIGHT = 900;
    private static final double X_START = 0.0;
    private static final double X_END = 7.0;
    private static final double Y_START = 1.0;

    // Коэффициенты для методов Адамса
    // Адамс 5-го порядка
    private static final double ADAMS5_C0 = 1901.0 / 720.0;
    private static final double ADAMS5_C1 = -2774.0 / 720.0;
    private static final double ADAMS5_C2 = 2616.0 / 720.0;
    private static final double ADAMS5_C3 = -1274.0 / 720.0;
    private static final double ADAMS5_C4 = 251.0 / 720.0;

    private JComboBox<String> methodCombo;
    private JComboBox<String> stepCombo;
    private JTextField toleranceField;
    private JButton solveButton;
    private JButton analyzeButton;
    private JButton clearPlotButton;
    private PlotPanel plotPanel;
    private JTextArea resultArea;
    private JProgressBar progressBar;
    private JTabbedPane tabbedPane;
    private JLabel statusLabel;
    private ExecutorService executor;

    private static final Color COLOR_EXACT = new Color(220, 20, 60);
    private static final Color COLOR_EULER = new Color(255, 140, 0);
    private static final Color COLOR_MOD_EULER = new Color(255, 100, 0);
    private static final Color COLOR_CORR_EULER = new Color(255, 80, 0);
    private static final Color COLOR_RK4 = new Color(30, 144, 255);
    private static final Color COLOR_RKM = new Color(138, 43, 226);
    private static final Color COLOR_ADAMS2 = new Color(60, 179, 113);
    private static final Color COLOR_ADAMS3 = new Color(50, 160, 100);
    private static final Color COLOR_ADAMS4 = new Color(40, 140, 90);
    private static final Color COLOR_ADAMS5 = new Color(30, 120, 80);

    public ODESolverFrame() {
        setTitle("Вариант 9: y' = cos(x) - y + 5 | Методы: Рунге-Кутты 4 + Адамса 5");
        setSize(WIDTH, HEIGHT);
        setLocationRelativeTo(null);

        executor = Executors.newSingleThreadExecutor();
        initComponents();
        setupLayout();
        setDefaultValues();
    }

    private void initComponents() {
        methodCombo = new JComboBox<>(new String[]{
                "Метод Эйлера",
                "Метод Рунге-Кутты 4-го порядка",
                "Метод Рунге-Кутты-Мерсона",
                "Метод Адамса 5-го порядка",
                "Сравнение всех методов"
        });

        stepCombo = new JComboBox<>(new String[]{
                "0.5",
                "0.2",
                "0.1",
                "0.05",
                "0.02",
                "0.01",
                "0.005"
        });

        toleranceField = new JTextField(10);
        solveButton = new JButton("Решить");
        analyzeButton = new JButton("Анализ влияния шага интегрирования");
        clearPlotButton = new JButton("Очистить график");
        plotPanel = new PlotPanel();
        resultArea = new JTextArea(20, 50);
        resultArea.setEditable(false);
        resultArea.setFont(new Font("Monospaced", Font.PLAIN, 11));
        progressBar = new JProgressBar();
        progressBar.setStringPainted(true);
        tabbedPane = new JTabbedPane();
        statusLabel = new JLabel("Готов");
        statusLabel.setBorder(BorderFactory.createEmptyBorder(5, 10, 5, 10));

        solveButton.addActionListener(e -> solveODE());
        analyzeButton.addActionListener(e -> analyzeStepInfluence());
        clearPlotButton.addActionListener(e -> clearPlot());
    }

    private void setDefaultValues() {
        stepCombo.setSelectedItem("0.05");
        toleranceField.setText("1e-6");
    }

    private void setupLayout() {
        setLayout(new BorderLayout());

        JPanel controlPanel = new JPanel(new GridBagLayout());
        controlPanel.setBorder(BorderFactory.createTitledBorder(
                BorderFactory.createEtchedBorder(), "Параметры",
                TitledBorder.LEFT, TitledBorder.TOP, new Font("Arial", Font.BOLD, 12)));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(5, 5, 5, 5);

        gbc.gridx = 0;
        gbc.gridy = 0;
        controlPanel.add(new JLabel("Метод:"), gbc);
        gbc.gridx = 1;
        methodCombo.setPreferredSize(new Dimension(230, 25));
        controlPanel.add(methodCombo, gbc);

        gbc.gridx = 2;
        controlPanel.add(new JLabel("Шаг h:"), gbc);
        gbc.gridx = 3;
        stepCombo.setPreferredSize(new Dimension(80, 25));
        controlPanel.add(stepCombo, gbc);

        gbc.gridx = 4;
        controlPanel.add(new JLabel("Точность ε (для РКМ):"), gbc);
        gbc.gridx = 5;
        toleranceField.setPreferredSize(new Dimension(80, 25));
        controlPanel.add(toleranceField, gbc);

        gbc.gridx = 6;
        controlPanel.add(solveButton, gbc);
        gbc.gridx = 7;
        controlPanel.add(analyzeButton, gbc);
        gbc.gridx = 8;
        controlPanel.add(clearPlotButton, gbc);

        JPanel resultPanel = new JPanel(new BorderLayout());
        resultPanel.setBorder(BorderFactory.createTitledBorder("Результаты"));

        tabbedPane.addTab("Текстовый вывод", new JScrollPane(resultArea));
        tabbedPane.addTab("График", plotPanel);

        resultPanel.add(tabbedPane, BorderLayout.CENTER);

        JPanel bottomPanel = new JPanel(new BorderLayout());
        bottomPanel.add(progressBar, BorderLayout.CENTER);
        bottomPanel.add(statusLabel, BorderLayout.EAST);

        resultPanel.add(bottomPanel, BorderLayout.SOUTH);

        add(controlPanel, BorderLayout.NORTH);
        add(resultPanel, BorderLayout.CENTER);
    }

    private boolean validateInputs() {
        try {
            String toleranceText = toleranceField.getText().trim();

            if (toleranceText.isEmpty()) {
                showError("Точность не может быть пустой!");
                return false;
            }

            double eps = Double.parseDouble(toleranceText);
            if (eps <= 0) {
                showError("Точность должна быть положительным числом!");
                return false;
            }
            if (eps > 1e-3) {
                showError("Точность слишком низкая! Рекомендуемое значение: ε ≤ 1e-3");
                return false;
            }
            if (eps < 1e-12) {
                showError("Точность слишком высокая! Это может привести к бесконечному циклу.");
                return false;
            }

            return true;
        } catch (NumberFormatException e) {
            showError("Ошибка формата числа!\n" + e.getMessage());
            return false;
        }
    }

    private void showError(String message) {
        SwingUtilities.invokeLater(() -> {
            JOptionPane.showMessageDialog(this, message, "Ошибка ввода", JOptionPane.ERROR_MESSAGE);
            resultArea.setText("ОШИБКА: " + message + "\n\nПожалуйста, исправьте параметры и повторите попытку.");
        });
    }

    private void clearPlot() {
        plotPanel.clear();
        plotPanel.addSeries("Точное решение", generateExactPoints(0.01), COLOR_EXACT, 2.5f);
        plotPanel.repaint();

        SwingUtilities.invokeLater(() -> {
            statusLabel.setText("График очищен");
            resultArea.setText("График очищен. Нажмите 'Решить' для построения нового графика.");
        });

        new Timer(2000, e -> {
            statusLabel.setText("Готов");
            ((Timer) e.getSource()).stop();
        }).start();
    }

    private double f(double x, double y) {
        return Main.f(x, y);
    }

    private double exactSolution(double x) {
        return Main.exactSolution(x);
    }

    private void setStatus(String status) {
        SwingUtilities.invokeLater(() -> statusLabel.setText(status));
    }

    private void solveODE() {
        if (methodCombo.getSelectedItem().equals("Метод Рунге-Кутты-Мерсона") && !validateInputs()) {
            return;
        }

        solveButton.setEnabled(false);
        progressBar.setIndeterminate(true);
        setStatus("Вычисление...");

        executor.submit(() -> {
            try {
                double h = Double.parseDouble((String) stepCombo.getSelectedItem());
                String method = (String) methodCombo.getSelectedItem();

                SwingUtilities.invokeLater(() -> {
                    plotPanel.clear();
                    plotPanel.addSeries("Точное решение", generateExactPoints(0.01), COLOR_EXACT, 2.5f);
                });

                StringBuilder results = new StringBuilder();
                results.append("═══════════════════════════════════════════════════════════════════════════════════\n");
                results.append(String.format(" РЕШЕНИЕ ОДУ: y' = cos(x) - y + 5\n"));
                results.append(String.format(" Начальные условия: x₀ = %.0f, y₀ = %.0f\n", X_START, Y_START));
                results.append(String.format(" Интервал: [%.0f; %.0f]\n", X_START, X_END));
                results.append("═══════════════════════════════════════════════════════════════════════════════════\n\n");

                long startTime = System.nanoTime();

                switch (method) {
                    case "Метод Эйлера":
                        List<Point2D> eulerPoints = eulerMethod(h);
                        SwingUtilities.invokeLater(() ->
                                plotPanel.addSeries("Метод Эйлера", eulerPoints, COLOR_EULER, 1.5f));
                        results.append(formatResults(eulerPoints, "Метод Эйлера", h,
                                System.nanoTime() - startTime));
                        break;
                    case "Метод Рунге-Кутты 4-го порядка":
                        List<Point2D> rk4Points = rungeKutta4(h);
                        SwingUtilities.invokeLater(() ->
                                plotPanel.addSeries("Рунге-Кутта 4", rk4Points, COLOR_RK4, 1.5f));
                        results.append(formatResults(rk4Points, "Метод Рунге-Кутты 4-го порядка", h,
                                System.nanoTime() - startTime));
                        break;
                    case "Метод Рунге-Кутты-Мерсона":
                        double eps = Double.parseDouble(toleranceField.getText());
                        List<Point2D> rkmPoints = rungeKuttaMerson(eps);
                        SwingUtilities.invokeLater(() ->
                                plotPanel.addSeries("Рунге-Кутта-Мерсон", rkmPoints, COLOR_RKM, 1.5f));
                        results.append(formatResultsAdaptive(rkmPoints, "Метод Рунге-Кутты-Мерсона", eps,
                                System.nanoTime() - startTime));
                        break;
                    case "Метод Адамса 5-го порядка":
                        List<Point2D> adams5Points = adams5Method(h);
                        SwingUtilities.invokeLater(() ->
                                plotPanel.addSeries("Адамс 5", adams5Points, COLOR_ADAMS5, 1.5f));
                        results.append(formatResults(adams5Points, "Метод Адамса 5-го порядка", h,
                                System.nanoTime() - startTime));
                        break;
                    case "Сравнение всех методов":
                        compareAllMethodsInternal(h);
                        results.append(compareAllMethodsText(h, System.nanoTime() - startTime));
                        break;
                }

                String finalResults = results.toString();
                SwingUtilities.invokeLater(() -> {
                    resultArea.setText(finalResults);
                    resultArea.setCaretPosition(0);
                    tabbedPane.setSelectedIndex(1);
                    plotPanel.repaint();
                });

            } catch (NumberFormatException e) {
                SwingUtilities.invokeLater(() ->
                        resultArea.setText("Ошибка: Некорректный формат шага или точности\n\n" + e.getMessage()));
            } catch (Exception e) {
                SwingUtilities.invokeLater(() ->
                        resultArea.setText("Ошибка при вычислениях:\n" + e.getMessage()));
                e.printStackTrace();
            } finally {
                SwingUtilities.invokeLater(() -> {
                    solveButton.setEnabled(true);
                    progressBar.setIndeterminate(false);
                    setStatus("Готов");
                });
            }
        });
    }

    // Метод Эйлера
    private List<Point2D> eulerMethod(double h) {
        List<Point2D> points = new ArrayList<>();
        int steps = (int) Math.ceil((X_END - X_START) / h);
        double x = X_START;
        double y = Y_START;
        points.add(new Point2D(x, y));

        for (int i = 0; i < steps; i++) {
            y = y + h * f(x, y);
            x = x + h;
            if (x > X_END + 1e-10) break;
            points.add(new Point2D(x, y));
        }

        return points;
    }

    // Метод Рунге-Кутты 4-го порядка
    private List<Point2D> rungeKutta4(double h) {
        List<Point2D> points = new ArrayList<>();
        int steps = (int) Math.ceil((X_END - X_START) / h);
        double x = X_START;
        double y = Y_START;
        points.add(new Point2D(x, y));

        for (int i = 0; i < steps; i++) {
            double k1 = f(x, y);
            double k2 = f(x + h / 2, y + h * k1 / 2);
            double k3 = f(x + h / 2, y + h * k2 / 2);
            double k4 = f(x + h, y + h * k3);

            y = y + h * (k1 + 2 * k2 + 2 * k3 + k4) / 6;
            x = x + h;
            if (x > X_END + 1e-10) break;
            points.add(new Point2D(x, y));
        }

        return points;
    }

    // Метод Рунге-Кутты-Мерсона (адаптивный шаг)
    private List<Point2D> rungeKuttaMerson(double epsilon) {
        List<Point2D> points = new ArrayList<>();
        double x = X_START;
        double y = Y_START;
        points.add(new Point2D(x, y));

        double h = 0.1;
        double minH = 1e-6;
        double maxH = 0.2;

        while (x < X_END - 1e-10) {
            double currentH = Math.min(h, X_END - x);
            if (currentH < minH) {
                currentH = minH;
            }

            double k1 = currentH * f(x, y);
            double k2 = currentH * f(x + currentH / 3, y + k1 / 3);
            double k3 = currentH * f(x + currentH / 3, y + k1 / 6 + k2 / 6);
            double k4 = currentH * f(x + currentH / 2, y + k1 / 8 + 3 * k3 / 8);
            double k5 = currentH * f(x + currentH, y + k1 / 2 - 3 * k3 / 2 + 2 * k4);

            double delta = Math.abs(k1 - 9 * k3 + 8 * k4 - k5) / 30.0;

            if (delta > epsilon && currentH > minH) {
                h = currentH / 2;
                continue;
            }

            y = y + (k1 + 4 * k4 + k5) / 6;
            x = x + currentH;
            points.add(new Point2D(x, y));

            if (delta < epsilon / 10) {
                h = Math.min(currentH * 1.5, maxH);
            } else {
                h = currentH;
            }
        }

        return points;
    }

    // Метод Адамса 5-го порядка
    private List<Point2D> adams5Method(double h) {
        List<Point2D> points = new ArrayList<>();
        int steps = (int) Math.ceil((X_END - X_START) / h);

        double x = X_START;
        double y = Y_START;
        points.add(new Point2D(x, y));

        // Получаем первые 5 точек методом Рунге-Кутты 4-го порядка
        for (int i = 0; i < 4; i++) {
            double k1 = f(x, y);
            double k2 = f(x + h / 2, y + h * k1 / 2);
            double k3 = f(x + h / 2, y + h * k2 / 2);
            double k4 = f(x + h, y + h * k3);
            y = y + h * (k1 + 2 * k2 + 2 * k3 + k4) / 6;
            x = x + h;
            points.add(new Point2D(x, y));
        }

        double[] F = new double[5];
        for (int i = 0; i < 5; i++) {
            F[i] = f(points.get(i).x, points.get(i).y);
        }

        for (int i = 4; i < steps; i++) {
            double yPrev = points.get(i).y;
            double xPrev = points.get(i).x;

            double yNext = yPrev + h * (ADAMS5_C0 * F[4] +
                    ADAMS5_C1 * F[3] +
                    ADAMS5_C2 * F[2] +
                    ADAMS5_C3 * F[1] +
                    ADAMS5_C4 * F[0]);

            double xNext = xPrev + h;
            if (xNext > X_END + 1e-10) break;

            points.add(new Point2D(xNext, yNext));

            // Сдвигаем массив F
            F[0] = F[1];
            F[1] = F[2];
            F[2] = F[3];
            F[3] = F[4];
            F[4] = f(xNext, yNext);
        }

        return points;
    }

    private List<Point2D> generateExactPoints(double step) {
        List<Point2D> points = new ArrayList<>();
        for (double x = X_START; x <= X_END + 1e-10; x += step) {
            points.add(new Point2D(x, exactSolution(x)));
        }
        return points;
    }

    private double computeMaxError(List<Point2D> numerical) {
        double maxError = 0.0;
        for (Point2D p : numerical) {
            double exact = exactSolution(p.x);
            double error = Math.abs(p.y - exact);
            if (error > maxError) maxError = error;
        }
        return maxError;
    }

    private String formatResults(List<Point2D> points, String methodName, double h, long timeNano) {
        StringBuilder sb = new StringBuilder();
        double timeMs = timeNano / 1_000_000.0;

        sb.append("┌──────────────────────────────────────────────────────────────────────────────────────────────────┐\n");
        sb.append(String.format("│ %-96s │\n", methodName));
        sb.append("├──────────────────────────────────────────────────────────────────────────────────────────────────┤\n");
        sb.append(String.format("│ Шаг: h = %-10g │ Количество шагов: %-8d │ Время: %.2f ms │\n",
                h, points.size() - 1, timeMs));
        sb.append("├──────────────────────────────────────────────────────────────────────────────────────────────────┤\n");
        sb.append("│     x     │       численное       │        точное        │       ошибка       │\n");
        sb.append("├──────────────────────────────────────────────────────────────────────────────────────────────────┤\n");

        int stepCount = Math.min(points.size(), 12);
        int step = Math.max(1, (points.size() - 1) / 11);

        double maxError = 0.0;
        double sumError = 0.0;
        Point2D maxErrorPoint = points.get(0);

        for (int i = 0; i < stepCount; i++) {
            int idx = Math.min(i * step, points.size() - 1);
            Point2D p = points.get(idx);
            double exact = exactSolution(p.x);
            double error = Math.abs(p.y - exact);
            if (error > maxError) {
                maxError = error;
                maxErrorPoint = p;
            }
            sumError += error;

            sb.append(String.format("│ %9.4f │ %20.12f │ %20.12f │ %13.2e │\n",
                    p.x, p.y, exact, error));
        }

        sb.append("├──────────────────────────────────────────────────────────────────────────────────────────────────┤\n");
        sb.append(String.format("│ МАКСИМАЛЬНАЯ ОШИБКА: %.2e (при x=%.4f) %37s │\n",
                maxError, maxErrorPoint.x, ""));
        sb.append(String.format("│ СРЕДНЯЯ ОШИБКА: %.2e %60s │\n", sumError / stepCount, ""));
        sb.append("└──────────────────────────────────────────────────────────────────────────────────────────────────┘\n\n");

        return sb.toString();
    }

    private String formatResultsAdaptive(List<Point2D> points, String methodName, double eps, long timeNano) {
        StringBuilder sb = new StringBuilder();
        double timeMs = timeNano / 1_000_000.0;

        sb.append("┌──────────────────────────────────────────────────────────────────────────────────────────────────┐\n");
        sb.append(String.format("│ %-96s │\n", methodName));
        sb.append("├──────────────────────────────────────────────────────────────────────────────────────────────────┤\n");
        sb.append(String.format("│ Точность: ε = %-10g │ Количество шагов: %-8d │ Время: %.2f ms │\n",
                eps, points.size() - 1, timeMs));
        sb.append("├──────────────────────────────────────────────────────────────────────────────────────────────────┤\n");
        sb.append("│     x     │       численное       │        точное        │       ошибка       │\n");
        sb.append("├──────────────────────────────────────────────────────────────────────────────────────────────────┤\n");

        int stepCount = Math.min(points.size(), 12);
        int step = Math.max(1, (points.size() - 1) / 11);

        double maxError = 0.0;
        double sumError = 0.0;

        for (int i = 0; i < stepCount; i++) {
            int idx = Math.min(i * step, points.size() - 1);
            Point2D p = points.get(idx);
            double exact = exactSolution(p.x);
            double error = Math.abs(p.y - exact);
            maxError = Math.max(maxError, error);
            sumError += error;

            sb.append(String.format("│ %9.4f │ %20.12f │ %20.12f │ %13.2e │\n",
                    p.x, p.y, exact, error));
        }

        sb.append("├──────────────────────────────────────────────────────────────────────────────────────────────────┤\n");
        sb.append(String.format("│ МАКСИМАЛЬНАЯ ОШИБКА: %.2e %60s │\n", maxError, ""));
        sb.append(String.format("│ СРЕДНЯЯ ОШИБКА: %.2e %60s │\n", sumError / stepCount, ""));
        sb.append("└──────────────────────────────────────────────────────────────────────────────────────────────────┘\n\n");

        return sb.toString();
    }

    // Анализ влияния шага интегрирования
    private void analyzeStepInfluence() {
        analyzeButton.setEnabled(false);
        progressBar.setIndeterminate(true);
        setStatus("Анализ влияния шага интегрирования...");

        executor.submit(() -> {
            StringBuilder sb = new StringBuilder();

            double[] steps = {0.5, 0.2, 0.1, 0.05, 0.02, 0.01, 0.005};

            sb.append("═══════════════════════════════════════════════════════════════════════════════════════════════════════════════════════\n");
            sb.append("АНАЛИЗ ВЛИЯНИЯ ШАГА ИНТЕГРИРОВАНИЯ\n");
            sb.append("Уравнение: y' = cos(x) - y + 5, начальные условия: x₀ = 0, y₀ = 1, интервал: [0; 7]\n");
            sb.append("═══════════════════════════════════════════════════════════════════════════════════════════════════════════════════════\n\n");

            sb.append(String.format("%-12s │ %-22s │ %-22s │ %-22s │ %-22s\n",
                    "Шаг h", "Ошибка Эйлера", "Ошибка РК4", "Ошибка РК-Мерсон", "Ошибка Адамс5"));
            sb.append("─────────────────────────────────────────────────────────────────────────────────────────────────────────────────────\n");

            Map<Double, List<Point2D>> resultsCache = new HashMap<>();

            for (double h : steps) {
                List<Point2D> euler = eulerMethod(h);
                List<Point2D> rk4 = rungeKutta4(h);
                List<Point2D> rkm = rungeKuttaMerson(1e-6);
                List<Point2D> adams5 = adams5Method(h);

                double eulerError = computeMaxError(euler);
                double rk4Error = computeMaxError(rk4);
                double rkmError = computeMaxError(rkm);
                double adams5Error = computeMaxError(adams5);

                sb.append(String.format("%-12g │ %-22.2e │ %-22.2e │ %-22.2e │ %-22.2e\n",
                        h, eulerError, rk4Error, rkmError, adams5Error));
            }

            sb.append("\n");
            sb.append("═══════════════════════════════════════════════════════════════════════════════════════════════════════════════════════\n");
            sb.append("ВЫВОДЫ ПО АНАЛИЗУ ВЛИЯНИЯ ШАГА\n");
            sb.append("═══════════════════════════════════════════════════════════════════════════════════════════════════════════════════════\n\n");

            sb.append("1. МЕТОД ЭЙЛЕРА (порядок точности O(h)):\n");
            sb.append("   → При уменьшении шага в 2 раза ошибка уменьшается примерно в 2 раза\n");
            sb.append("   → Требует очень малого шага (h ≤ 0.01) для достижения приемлемой точности\n");
            sb.append("   → При h = 0.5 решение может быть неустойчивым или сильно искажённым\n\n");

            sb.append("2. МЕТОД РУНГЕ-КУТТЫ 4-ГО ПОРЯДКА (порядок точности O(h⁴)):\n");
            sb.append("   → При уменьшении шага в 2 раза ошибка уменьшается примерно в 16 раз\n");
            sb.append("   → Уже при h = 0.1 даёт хорошую точность (~10⁻⁵)\n");
            sb.append("   → Оптимальное соотношение точность/скорость\n\n");

            sb.append("3. МЕТОД РУНГЕ-КУТТЫ-МЕРСОНА (адаптивный шаг):\n");
            sb.append("   → Автоматически подбирает шаг для достижения заданной точности\n");
            sb.append("   → В местах быстрого изменения функции шаг уменьшается\n");
            sb.append("   → Позволяет контролировать локальную погрешность на каждом шаге\n\n");

            sb.append("4. МЕТОД АДАМСА 5-ГО ПОРЯДКА (порядок точности O(h⁵)):\n");
            sb.append("   → Наивысшая точность среди методов с фиксированным шагом\n");
            sb.append("   → Требует предварительного вычисления 5 начальных точек\n");
            sb.append("   → Требует больше памяти для хранения предыдущих значений\n\n");

            sb.append("═══════════════════════════════════════════════════════════════════════════════════════════════════════════════════════\n");
            sb.append("РЕКОМЕНДАЦИИ ПО ВЫБОРУ ШАГА\n");
            sb.append("═══════════════════════════════════════════════════════════════════════════════════════════════════════════════════════\n\n");
            sb.append("• Для метода Эйлера рекомендуется h ≤ 0.01\n");
            sb.append("• Для метода Рунге-Кутты 4 рекомендуется h = 0.05 ÷ 0.1\n");
            sb.append("• Для метода Адамса 5 рекомендуется h = 0.05 ÷ 0.1\n");
            sb.append("• Метод Рунге-Кутты-Мерсона автоматически подбирает оптимальный шаг\n");

            final String result = sb.toString();
            SwingUtilities.invokeLater(() -> {
                resultArea.setText(result);
                tabbedPane.setSelectedIndex(0);
                analyzeButton.setEnabled(true);
                progressBar.setIndeterminate(false);
                setStatus("Анализ завершен");

                // Показываем наглядное сравнение на графике
                plotPanel.clear();
                plotPanel.addSeries("Точное решение", generateExactPoints(0.01), COLOR_EXACT, 2.5f);
                plotPanel.addSeries("Эйлер (h=0.05)", eulerMethod(0.05), COLOR_EULER, 1.5f);
                plotPanel.addSeries("РК4 (h=0.05)", rungeKutta4(0.05), COLOR_RK4, 1.5f);
                plotPanel.addSeries("РК-Мерсон (ε=1e-6)", rungeKuttaMerson(1e-6), COLOR_RKM, 1.5f);
                plotPanel.addSeries("Адамс5 (h=0.05)", adams5Method(0.05), COLOR_ADAMS5, 1.5f);
                plotPanel.repaint();
            });
        });
    }

    private void compareAllMethodsInternal(double h) {
        SwingUtilities.invokeLater(() -> {
            plotPanel.clear();
            plotPanel.addSeries("Точное решение", generateExactPoints(0.01), COLOR_EXACT, 2.5f);
            plotPanel.addSeries("Метод Эйлера", eulerMethod(h), COLOR_EULER, 1.5f);
            plotPanel.addSeries("Рунге-Кутта 4", rungeKutta4(h), COLOR_RK4, 1.5f);
            plotPanel.addSeries("Рунге-Кутта-Мерсон", rungeKuttaMerson(1e-6), COLOR_RKM, 1.5f);
            plotPanel.addSeries("Адамс 5", adams5Method(h), COLOR_ADAMS5, 1.5f);
            plotPanel.repaint();
        });
    }

    private String compareAllMethodsText(double h, long timeNano) {
        StringBuilder sb = new StringBuilder();
        double timeMs = timeNano / 1_000_000.0;

        sb.append("═══════════════════════════════════════════════════════════════════════════════════\n");
        sb.append("СРАВНЕНИЕ ВСЕХ МЕТОДОВ\n");
        sb.append("═══════════════════════════════════════════════════════════════════════════════════\n\n");
        sb.append(String.format("Параметры сравнения: шаг h = %g, интервал [%.0f; %.0f]\n\n", h, X_START, X_END));

        List<Point2D> euler = eulerMethod(h);
        List<Point2D> rk4 = rungeKutta4(h);
        List<Point2D> rkm = rungeKuttaMerson(1e-6);
        List<Point2D> adams5 = adams5Method(h);

        sb.append(String.format("%-32s │ %-18s │ %-18s │ %-10s\n",
                "Метод", "Max ошибка", "Средняя ошибка", "Шагов"));
        sb.append("─────────────────────────────────────────────────────────────────────────────────\n");

        sb.append(String.format("%-32s │ %-18.2e │ %-18.2e │ %-10d\n",
                "Метод Эйлера", computeMaxError(euler), computeAvgError(euler), euler.size() - 1));
        sb.append(String.format("%-32s │ %-18.2e │ %-18.2e │ %-10d\n",
                "Рунге-Кутта 4", computeMaxError(rk4), computeAvgError(rk4), rk4.size() - 1));
        sb.append(String.format("%-32s │ %-18.2e │ %-18.2e │ %-10d\n",
                "Рунге-Кутта-Мерсон", computeMaxError(rkm), computeAvgError(rkm), rkm.size() - 1));
        sb.append(String.format("%-32s │ %-18.2e │ %-18.2e │ %-10d\n",
                "Адамс 5", computeMaxError(adams5), computeAvgError(adams5), adams5.size() - 1));

        return sb.toString();
    }

    private double computeAvgError(List<Point2D> numerical) {
        double sumError = 0.0;
        for (Point2D p : numerical) {
            double exact = exactSolution(p.x);
            sumError += Math.abs(p.y - exact);
        }
        return sumError / numerical.size();
    }
}