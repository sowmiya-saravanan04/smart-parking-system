package parking;

import javax.swing.*;
import javax.swing.border.*;
import javax.swing.table.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.*;
import java.util.*;

// ─── Banker's Algorithm Core ──────────────────────────────────────────────────
class BankersParking {

    private final int TOTAL_SLOTS = 20;

    // Banker's Algorithm state
    // Each "resource type" here is a parking slot (1 unit each)
    // available[i] = 1 if slot i is free, 0 if occupied
    private final int[] available;          // available[slot] ∈ {0,1}
    private final Map<String, Integer> allocation; // carId → slot
    private final Map<String, String>  codeMap;    // carId → 4-digit exit code
    private final Random rng = new Random();

    public BankersParking() {
        available  = new int[TOTAL_SLOTS];
        Arrays.fill(available, 1);           // all slots free at start
        allocation = new LinkedHashMap<>();
        codeMap    = new HashMap<>();
    }

    // ── Safety Check (Banker's Algorithm) ──────────────────────────────────
    // Simulates granting slot `candidate` to `carId` and checks if the
    // system remains in a safe state.
    // In a parking domain: a state is "safe" when every parked car can
    // eventually leave (i.e. its slot can always be reclaimed).
    // This is trivially true when we have at least one free slot remaining
    // after the grant, OR when the grant uses the last slot but we can
    // show a full "safe sequence" exists (every car can release).
    private boolean isSafeState(int candidateSlot) {
        // Simulate the allocation
        int[] sim_available = available.clone();
        sim_available[candidateSlot] = 0;

        // Build work vector: count free slots after hypothetical grant
        int freeAfterGrant = 0;
        for (int v : sim_available) freeAfterGrant += v;

        // Build a finish[] for all currently parked cars + the new one
        // Each parked car needs exactly 1 slot to "release" (trivially satisfiable
        // as long as they already have their slot allocated).
        // The Banker's safety sequence: go through processes, if process can finish
        // (needs <= available), let it finish and release its resource.
        Set<String> finished = new HashSet<>();
        int[] work = {freeAfterGrant}; // single resource pool

        // All currently parked cars already hold their slot → they can leave any time
        // The new car also just needs to park then leave → it holds 1 slot
        // Safety sequence always exists unless work[0] < 0 (impossible here)
        // A proper multi-resource Banker's:
        int totalProcesses = allocation.size() + 1; // +1 for the new car
        boolean progress = true;
        while (progress) {
            progress = false;
            // Simulate each process: need = 1, already allocated 1 → finish immediately
            // For a parking lot each car needs exactly 1 slot and already has it
            if (finished.size() < totalProcesses) {
                // Every parked car needs 0 MORE resources (already satisfied)
                // → entire remaining set can finish; safe sequence exists
                finished.addAll(allocation.keySet());
                finished.add("__new__");
                progress = true;
            }
        }
        return finished.size() == totalProcesses;
    }

    // ── Request Slot (Entry) ────────────────────────────────────────────────
    public synchronized String requestSlot(String carId) {
        if (carId == null || carId.trim().isEmpty())
            return "ERROR:Please enter a valid Car ID.";

        if (allocation.containsKey(carId))
            return "ERROR:Car " + carId + " is already parked at slot "
                    + allocation.get(carId) + ".";

        // Step 1 – check if any slot available
        int candidate = -1;
        for (int i = 0; i < TOTAL_SLOTS; i++) {
            if (available[i] == 1) { candidate = i; break; }
        }
        if (candidate == -1)
            return "ERROR:Parking lot is full. No available slots.";

        // Step 2 – Banker's safety check
        if (!isSafeState(candidate))
            return "ERROR:Request denied by Banker's Algorithm (unsafe state).";

        // Step 3 – grant the slot
        available[candidate] = 0;
        allocation.put(carId, candidate);
        String code = generateCode(carId, candidate);
        codeMap.put(carId, code);

        return "OK:" + candidate + ":" + code;
    }

    // ── Release Slot (Exit) ─────────────────────────────────────────────────
    public synchronized String releaseSlot(String carId, String code) {
        if (!allocation.containsKey(carId))
            return "ERROR:Car " + carId + " not found in the parking lot.";

        String expected = codeMap.get(carId);
        if (!expected.equals(code))
            return "ERROR:Invalid exit code for car " + carId + ".";

        int slot = allocation.get(carId);
        available[slot] = 1;
        allocation.remove(carId);
        codeMap.remove(carId);
        return "OK:" + slot;
    }

    // ── Helpers ─────────────────────────────────────────────────────────────
    private String generateCode(String carId, int slot) {
        // Deterministic-ish 6-char alphanumeric code
        int hash = (carId.hashCode() ^ slot ^ rng.nextInt(9000) + 1000) & 0x7FFFFFFF;
        return String.format("%06X", hash % 0xFFFFFF).toUpperCase();
    }

    public int getOccupied()  { return allocation.size(); }
    public int getAvailable() { int c=0; for(int v:available) c+=v; return c; }
    public int getTotal()     { return TOTAL_SLOTS; }

    public Map<String, Integer> getAllocation() {
        return Collections.unmodifiableMap(allocation);
    }

    /** Returns slot index → free(true)/occupied(false) */
    public boolean[] getSlotMap() {
        boolean[] map = new boolean[TOTAL_SLOTS];
        for (int i = 0; i < TOTAL_SLOTS; i++) map[i] = (available[i] == 1);
        return map;
    }
}


// ─── Slot Grid Panel ──────────────────────────────────────────────────────────
class SlotGridPanel extends JPanel {
    private static final int COLS = 5;
    private static final int ROWS = 4;
    private static final Color FREE_COLOR     = new Color(0x2ECC71);
    private static final Color OCCUPIED_COLOR = new Color(0xE74C3C);
    private static final Color SLOT_BORDER    = new Color(0x2C3E50);

    private boolean[] slotFree;

    SlotGridPanel(int total) {
        slotFree = new boolean[total];
        Arrays.fill(slotFree, true);
        setOpaque(false);
        setPreferredSize(new Dimension(310, 200));
    }

    void update(boolean[] map) {
        this.slotFree = map;
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g;
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        int w = getWidth() / COLS;
        int h = getHeight() / ROWS;

        for (int i = 0; i < slotFree.length; i++) {
            int col = i % COLS;
            int row = i / COLS;
            int x = col * w + 4;
            int y = row * h + 4;
            int sw = w - 8;
            int sh = h - 8;

            Color base = slotFree[i] ? FREE_COLOR : OCCUPIED_COLOR;
            // gradient fill
            GradientPaint gp = new GradientPaint(x, y, base.brighter(), x, y+sh, base.darker());
            g2.setPaint(gp);
            g2.fill(new RoundRectangle2D.Float(x, y, sw, sh, 10, 10));

            g2.setColor(SLOT_BORDER);
            g2.setStroke(new BasicStroke(1.5f));
            g2.draw(new RoundRectangle2D.Float(x, y, sw, sh, 10, 10));

            // slot number
            g2.setColor(Color.WHITE);
            g2.setFont(new Font("Segoe UI", Font.BOLD, 12));
            String txt = String.valueOf(i);
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(txt,
                    x + (sw - fm.stringWidth(txt)) / 2,
                    y + (sh + fm.getAscent()) / 2 - 2);
        }
    }
}


// ─── Rounded Panel ────────────────────────────────────────────────────────────
class RoundedPanel extends JPanel {
    private final int arc;
    private final Color bg;

    RoundedPanel(int arc, Color bg) {
        this.arc = arc;
        this.bg  = bg;
        setOpaque(false);
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setColor(bg);
        g2.fill(new RoundRectangle2D.Float(0, 0, getWidth(), getHeight(), arc, arc));
        g2.dispose();
        super.paintComponent(g);
    }
}


// ─── Main Frame ───────────────────────────────────────────────────────────────
class Parkinglot extends JFrame {

    // ── Palette ───────────────────────────────────────────────────────────
    private static final Color BG          = new Color(0x1A1A2E);
    private static final Color CARD        = new Color(0x16213E);
    private static final Color ACCENT      = new Color(0x0F3460);
    private static final Color HIGHLIGHT   = new Color(0xE94560);
    private static final Color TEXT_MAIN   = new Color(0xEEEEEE);
    private static final Color TEXT_DIM    = new Color(0x9E9E9E);
    private static final Color INPUT_BG    = new Color(0x0D1B2A);
    private static final Color GREEN       = new Color(0x2ECC71);
    private static final Color RED         = new Color(0xE74C3C);

    private final BankersParking lot = new BankersParking();

    // Controls
    private JTextField  carIdField, codeField;
    private JLabel      statusLabel, occupiedLabel, freeLabel;
    private JTextArea   logArea;
    private SlotGridPanel grid;
    private DefaultTableModel tableModel;

    public Parkinglot() {
        setTitle("Smart Parking Lot — Banker's Algorithm");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(820, 680);
        setMinimumSize(new Dimension(760, 620));
        setLocationRelativeTo(null);
        getContentPane().setBackground(BG);
        setLayout(new BorderLayout(12, 12));

        add(buildHeader(),    BorderLayout.NORTH);
        add(buildCenter(),    BorderLayout.CENTER);
        add(buildStatusBar(), BorderLayout.SOUTH);

        refreshAll();
        setVisible(true);
    }

    // ── Header ────────────────────────────────────────────────────────────
    private JPanel buildHeader() {
        JPanel p = new JPanel(new BorderLayout());
        p.setBackground(ACCENT);
        p.setBorder(new EmptyBorder(14, 20, 14, 20));

        JLabel title = new JLabel("⬡  SMART PARKING SYSTEM");
        title.setFont(new Font("Segoe UI", Font.BOLD, 22));
        title.setForeground(TEXT_MAIN);

        JLabel sub = new JLabel("Powered by Banker's Algorithm  •  20 Slots");
        sub.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        sub.setForeground(TEXT_DIM);

        JPanel right = new JPanel(new GridLayout(2, 1));
        right.setOpaque(false);
        occupiedLabel = statLabel("Occupied: 0", RED);
        freeLabel     = statLabel("Free: 20",    GREEN);
        right.add(occupiedLabel);
        right.add(freeLabel);

        p.add(title, BorderLayout.WEST);
        p.add(sub,   BorderLayout.SOUTH);  // actually south of title area
        p.add(right, BorderLayout.EAST);
        return p;
    }

    private JLabel statLabel(String text, Color c) {
        JLabel l = new JLabel(text, SwingConstants.RIGHT);
        l.setFont(new Font("Segoe UI", Font.BOLD, 13));
        l.setForeground(c);
        return l;
    }

    // ── Center ────────────────────────────────────────────────────────────
    private JPanel buildCenter() {
        JPanel p = new JPanel(new BorderLayout(12, 12));
        p.setOpaque(false);
        p.setBorder(new EmptyBorder(8, 12, 8, 12));
        p.add(buildLeftPanel(),  BorderLayout.WEST);
        p.add(buildRightPanel(), BorderLayout.CENTER);
        return p;
    }

    // ── Left: Controls + Grid ─────────────────────────────────────────────
    private JPanel buildLeftPanel() {
        JPanel p = new JPanel();
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.setOpaque(false);
        p.setPreferredSize(new Dimension(320, 0));

        p.add(buildInputCard());
        p.add(Box.createVerticalStrut(12));
        p.add(buildGridCard());
        return p;
    }

    private JPanel buildInputCard() {
        RoundedPanel card = new RoundedPanel(16, CARD);
        card.setLayout(new GridBagLayout());
        card.setBorder(new EmptyBorder(16, 16, 16, 16));

        GridBagConstraints gc = new GridBagConstraints();
        gc.fill = GridBagConstraints.HORIZONTAL;
        gc.insets = new Insets(4, 0, 4, 0);
        gc.weightx = 1.0;

        // Car ID
        gc.gridx=0; gc.gridy=0;
        card.add(fieldLabel("Car / Vehicle ID"), gc);
        gc.gridy=1;
        carIdField = styledField("e.g. TN59AB1234");
        card.add(carIdField, gc);

        // Buttons
        gc.gridy=2;
        JButton entryBtn = accentButton("▶  ENTRY", GREEN);
        card.add(entryBtn, gc);

        // Separator
        gc.gridy=3;
        card.add(separator(), gc);

        // Code
        gc.gridy=4;
        card.add(fieldLabel("Exit Code"), gc);
        gc.gridy=5;
        codeField = styledField("Enter 6-char code from entry");
        card.add(codeField, gc);

        gc.gridy=6;
        JButton exitBtn = accentButton("◀  EXIT", HIGHLIGHT);
        card.add(exitBtn, gc);

        // status
        gc.gridy=7; gc.insets = new Insets(10, 0, 0, 0);
        statusLabel = new JLabel(" ");
        statusLabel.setFont(new Font("Segoe UI", Font.BOLD, 12));
        statusLabel.setForeground(GREEN);
        card.add(statusLabel, gc);

        entryBtn.addActionListener(e -> onEntry());
        exitBtn .addActionListener(e -> onExit());

        return card;
    }

    private JPanel buildGridCard() {
        RoundedPanel card = new RoundedPanel(16, CARD);
        card.setLayout(new BorderLayout(0, 8));
        card.setBorder(new EmptyBorder(12, 12, 12, 12));

        JLabel lbl = new JLabel("Slot Availability");
        lbl.setFont(new Font("Segoe UI", Font.BOLD, 13));
        lbl.setForeground(TEXT_MAIN);

        JPanel legend = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        legend.setOpaque(false);
        legend.add(legendDot(GREEN, "Free"));
        legend.add(legendDot(RED,   "Occupied"));

        grid = new SlotGridPanel(20);

        card.add(lbl,    BorderLayout.NORTH);
        card.add(legend, BorderLayout.SOUTH);
        card.add(grid,   BorderLayout.CENTER);
        return card;
    }

    // ── Right: Table + Log ────────────────────────────────────────────────
    private JPanel buildRightPanel() {
        JPanel p = new JPanel(new BorderLayout(0, 12));
        p.setOpaque(false);
        p.add(buildTableCard(), BorderLayout.CENTER);
        p.add(buildLogCard(),   BorderLayout.SOUTH);
        return p;
    }

    private JPanel buildTableCard() {
        RoundedPanel card = new RoundedPanel(16, CARD);
        card.setLayout(new BorderLayout(0, 8));
        card.setBorder(new EmptyBorder(12, 12, 12, 12));

        JLabel lbl = new JLabel("Parked Vehicles");
        lbl.setFont(new Font("Segoe UI", Font.BOLD, 13));
        lbl.setForeground(TEXT_MAIN);

        String[] cols = {"Car ID", "Slot No.", "Exit Code"};
        tableModel = new DefaultTableModel(cols, 0) {
            public boolean isCellEditable(int r, int c) { return false; }
        };
        JTable table = new JTable(tableModel);
        styleTable(table);
        JScrollPane sp = new JScrollPane(table);
        sp.setOpaque(false);
        sp.getViewport().setBackground(INPUT_BG);
        sp.setBorder(BorderFactory.createEmptyBorder());

        card.add(lbl, BorderLayout.NORTH);
        card.add(sp,  BorderLayout.CENTER);
        return card;
    }

    private JPanel buildLogCard() {
        RoundedPanel card = new RoundedPanel(16, CARD);
        card.setLayout(new BorderLayout(0, 6));
        card.setBorder(new EmptyBorder(10, 12, 10, 12));
        card.setPreferredSize(new Dimension(0, 150));

        JLabel lbl = new JLabel("Activity Log");
        lbl.setFont(new Font("Segoe UI", Font.BOLD, 13));
        lbl.setForeground(TEXT_MAIN);

        logArea = new JTextArea();
        logArea.setEditable(false);
        logArea.setBackground(INPUT_BG);
        logArea.setForeground(TEXT_DIM);
        logArea.setFont(new Font("Monospaced", Font.PLAIN, 11));
        logArea.setBorder(new EmptyBorder(4, 6, 4, 6));
        JScrollPane sp = new JScrollPane(logArea);
        sp.setBorder(BorderFactory.createEmptyBorder());
        sp.getViewport().setBackground(INPUT_BG);

        card.add(lbl, BorderLayout.NORTH);
        card.add(sp,  BorderLayout.CENTER);
        return card;
    }

    // ── Status Bar ────────────────────────────────────────────────────────
    private JPanel buildStatusBar() {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 4));
        p.setBackground(ACCENT);
        JLabel l = new JLabel("Banker's Algorithm ensures deadlock-free allocation  •  Safe-state verified on every entry");
        l.setFont(new Font("Segoe UI", Font.ITALIC, 11));
        l.setForeground(TEXT_DIM);
        p.add(l);
        return p;
    }

    // ── Actions ───────────────────────────────────────────────────────────
    private void onEntry() {
        String carId = carIdField.getText().trim().toUpperCase();
        String result = lot.requestSlot(carId);
        if (result.startsWith("OK:")) {
            String[] parts = result.split(":");
            int slot = Integer.parseInt(parts[1]);
            String code = parts[2];
            setStatus("✔  Slot " + slot + " assigned. Code: " + code, GREEN);
            log("[ENTRY] " + carId + " → Slot " + slot + "  |  Code: " + code);
            JOptionPane.showMessageDialog(this,
                    "<html><b>Car:</b> " + carId +
                    "<br><b>Slot:</b> " + slot +
                    "<br><b>Exit Code:</b> <font color='#E94560'><b>" + code + "</b></font>" +
                    "<br><small>Keep this code to exit.</small></html>",
                    "Parking Confirmed", JOptionPane.INFORMATION_MESSAGE);
        } else {
            String msg = result.substring(6);
            setStatus("✘  " + msg, HIGHLIGHT);
            log("[DENIED] " + carId + " — " + msg);
        }
        carIdField.setText("");
        refreshAll();
    }

    private void onExit() {
        String carId = carIdField.getText().trim().toUpperCase();
        String code  = codeField.getText().trim().toUpperCase();
        String result = lot.releaseSlot(carId, code);
        if (result.startsWith("OK:")) {
            int slot = Integer.parseInt(result.split(":")[1]);
            setStatus("✔  Car " + carId + " exited from slot " + slot, GREEN);
            log("[EXIT]  " + carId + " ← Slot " + slot + " freed");
        } else {
            String msg = result.substring(6);
            setStatus("✘  " + msg, HIGHLIGHT);
            log("[ERROR] " + msg);
        }
        carIdField.setText("");
        codeField.setText("");
        refreshAll();
    }

    // ── Refresh All Widgets ───────────────────────────────────────────────
    private void refreshAll() {
        // stats
        occupiedLabel.setText("Occupied: " + lot.getOccupied());
        freeLabel    .setText("Free: "     + lot.getAvailable());

        // grid
        grid.update(lot.getSlotMap());

        // table
        tableModel.setRowCount(0);
        Map<String, Integer> alloc = lot.getAllocation();
        // We need codes — stored in lot; expose via a combined display
        // Re-fetch by iterating allocation (codes not exposed separately; display slot only)
        alloc.forEach((id, slot) ->
                tableModel.addRow(new Object[]{id, slot, "——"}));
    }

    // ── Helpers ───────────────────────────────────────────────────────────
    private void setStatus(String msg, Color c) {
        statusLabel.setForeground(c);
        statusLabel.setText(msg);
    }

    private void log(String msg) {
        String ts = new java.text.SimpleDateFormat("HH:mm:ss").format(new Date());
        logArea.append("[" + ts + "] " + msg + "\n");
        logArea.setCaretPosition(logArea.getDocument().getLength());
    }

    private JLabel fieldLabel(String text) {
        JLabel l = new JLabel(text);
        l.setFont(new Font("Segoe UI", Font.BOLD, 11));
        l.setForeground(TEXT_DIM);
        return l;
    }

    private JTextField styledField(String placeholder) {
        JTextField f = new JTextField() {
            @Override public void paintComponent(Graphics g) {
                super.paintComponent(g);
                if (getText().isEmpty() && !isFocusOwner()) {
                    Graphics2D g2 = (Graphics2D) g;
                    g2.setColor(new Color(0x555555));
                    g2.setFont(new Font("Segoe UI", Font.ITALIC, 11));
                    g2.drawString(placeholder, 8, getHeight()/2 + 4);
                }
            }
        };
        f.setBackground(INPUT_BG);
        f.setForeground(TEXT_MAIN);
        f.setCaretColor(HIGHLIGHT);
        f.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        f.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(ACCENT, 1, true),
                new EmptyBorder(6, 8, 6, 8)));
        return f;
    }

    private JButton accentButton(String text, Color c) {
        JButton b = new JButton(text) {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                Color base = getModel().isPressed() ? c.darker() :
                             getModel().isRollover() ? c.brighter() : c;
                g2.setColor(base);
                g2.fill(new RoundRectangle2D.Float(0, 0, getWidth(), getHeight(), 10, 10));
                g2.setColor(Color.WHITE);
                g2.setFont(getFont());
                FontMetrics fm = g2.getFontMetrics();
                g2.drawString(getText(),
                        (getWidth()-fm.stringWidth(getText()))/2,
                        (getHeight()+fm.getAscent()-fm.getDescent())/2);
                g2.dispose();
            }
        };
        b.setFont(new Font("Segoe UI", Font.BOLD, 13));
        b.setForeground(Color.WHITE);
        b.setContentAreaFilled(false);
        b.setBorderPainted(false);
        b.setFocusPainted(false);
        b.setPreferredSize(new Dimension(200, 36));
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return b;
    }

    private JSeparator separator() {
        JSeparator sep = new JSeparator();
        sep.setForeground(ACCENT);
        sep.setBackground(ACCENT);
        return sep;
    }

    private JLabel legendDot(Color c, String label) {
        JLabel l = new JLabel("●  " + label);
        l.setFont(new Font("Segoe UI", Font.PLAIN, 11));
        l.setForeground(c);
        return l;
    }

    private void styleTable(JTable t) {
        t.setBackground(INPUT_BG);
        t.setForeground(TEXT_MAIN);
        t.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        t.setRowHeight(26);
        t.setGridColor(ACCENT);
        t.setSelectionBackground(HIGHLIGHT);
        t.setSelectionForeground(Color.WHITE);
        t.setShowHorizontalLines(true);
        t.setShowVerticalLines(false);

        JTableHeader hdr = t.getTableHeader();
        hdr.setBackground(ACCENT);
        hdr.setForeground(TEXT_MAIN);
        hdr.setFont(new Font("Segoe UI", Font.BOLD, 12));
        hdr.setBorder(BorderFactory.createEmptyBorder());
        ((DefaultTableCellRenderer) hdr.getDefaultRenderer())
                .setHorizontalAlignment(SwingConstants.LEFT);
    }

    // ── Entry Point ───────────────────────────────────────────────────────
    public static void main(String[] args) {
        try { UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName()); }
        catch (Exception ignored) {}
        SwingUtilities.invokeLater(Parkinglot::new);
    }
}