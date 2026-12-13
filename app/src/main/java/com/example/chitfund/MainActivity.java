package com.example.chitfund;

import android.content.Context;
import android.content.DialogInterface;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TableLayout;
import android.widget.TableRow;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.AutoCompleteTextView;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AlertDialog;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.tabs.TabLayout;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.Locale;

public class MainActivity extends AppCompatActivity {

    public DatabaseHelper dbHelper;
    public String chitId = null; 
    private String historyFilterChitId = "ALL"; 

    private AutoCompleteTextView spChitSelector;
    public AutoCompleteTextView spMembers;
    private AutoCompleteTextView spHistoryFilter;
    public Button btnSelectInstallments;
    private Button btnToggleMatrixOrientation;
    public TableLayout tlFundTable;
    public TableLayout tlAdvancesTable;
    private TableLayout tlGlobalSummaryTable; 
    private LinearLayout llGlobalSummaryContainer; 
    
    public Calendar dashboardDisplayCalendar = Calendar.getInstance();
    public TextView tvDashboardMonth;
    
    private LinearLayout llRemindersContainer; 
    public LinearLayout globalNoteContainer;
    public android.os.Handler notesAnimationHandler = new android.os.Handler();
    public Runnable notesAnimationRunnable;
    public int currentGlobalNoteIndex = 0;
    public ArrayList<String> currentGlobalNotesList = new ArrayList<>();
    public android.animation.ValueAnimator noteCardAnimator = null;
    
    public TextView tvFundTitle;
    public View llFormContainer;
    private TextView tvHistorySummary;

    public TableLayout tlHistoryTable;

    private View tabContainerMatrix;
    public View tabContainerCollect;
    private View tabContainerLedger;
    private View tabContainerAdvances;
    
    public int totalInstallmentsCount;
    public String frequencyType;
    public String firstInstallmentDateStr;

    private boolean isMatrixVertical = false;

    public HashMap<String, Double> globalPaymentsCache = new HashMap<>(); 
    public HashMap<String, ArrayList<String>> globalChitMembersCache = new HashMap<>(); 
    public HashMap<String, Integer> globalAdvanceStartCache = new HashMap<>(); 
    public HashMap<String, Double> globalAdvanceRateCache = new HashMap<>(); 
    public HashMap<String, String> globalAdvanceDateCache = new HashMap<>(); 
    
    public HashMap<String, Double> globalChitTotalAdvancesCache = new HashMap<>();
    public HashMap<String, ArrayList<Double>> globalChitAmountsCache = new HashMap<>();
    public HashMap<String, String> globalChitStartDatesCache = new HashMap<>();
    public HashMap<String, String> globalChitFrequenciesCache = new HashMap<>();
    public HashMap<String, Integer> globalChitInstallmentsCountCache = new HashMap<>();
    
    public ArrayList<Double> baseChitInstallmentAmounts = new ArrayList<>(); 
    
    private ArrayList<android.animation.ValueAnimator> activeSnakeAnimators = new ArrayList<>();
    private android.animation.ValueAnimator globalSummaryAnimator = null; 
    public ArrayList<Integer> selectedInstallmentsList = new ArrayList<>();
    
    public ArrayList<LedgerComponents.CloudChitItem> globalChitsList = new ArrayList<>();

    private static class DashboardChitSummary {
        String id;
        String name;
        double currentPending;
        double previousPending;
        double advancePending;
        double totalPayable;
        int advanceCount;

        DashboardChitSummary(String id, String name, double cur, double prev, double adv, double tot, int advCount) {
            this.id = id;
            this.name = name;
            this.currentPending = cur;
            this.previousPending = prev;
            this.advancePending = adv;
            this.totalPayable = tot;
            this.advanceCount = advCount;
        }
    }

    private ArrayList<DashboardChitSummary> dashboardChitSummaries = new ArrayList<>();
    
    public ArrayList<String> globalMembersList = new ArrayList<>();

    public DialogEngine dialogEngine;

    @Override
    protected void onCreate(Bundle Bundle) {
        super.onCreate(Bundle);
        setContentView(R.layout.activity_main);
        
        dbHelper = new DatabaseHelper(this);
        dialogEngine = new DialogEngine(this);

        spChitSelector = findViewById(R.id.spChitSelector);
        spMembers = findViewById(R.id.spMembers);
        spHistoryFilter = findViewById(R.id.spHistoryFilter);
        
        spChitSelector.setInputType(android.text.InputType.TYPE_NULL);
        spHistoryFilter.setInputType(android.text.InputType.TYPE_NULL);

        btnSelectInstallments = findViewById(R.id.btnSelectInstallments);
        btnToggleMatrixOrientation = findViewById(R.id.btnToggleMatrixOrientation);
        Button btnAddInstallment = findViewById(R.id.btnAddInstallment);
        tlFundTable = findViewById(R.id.tlFundTable);
        tlAdvancesTable = findViewById(R.id.tlAdvancesTable);
        tlGlobalSummaryTable = findViewById(R.id.tlGlobalSummaryTable);
        llGlobalSummaryContainer = findViewById(R.id.llGlobalSummaryContainer);
        tvFundTitle = findViewById(R.id.tvFundTitle);
        llFormContainer = findViewById(R.id.llFormContainer);
        
        tvDashboardMonth = findViewById(R.id.tvDashboardMonth);
        Button btnPrevMonth = findViewById(R.id.btnPrevMonth);
        Button btnNextMonth = findViewById(R.id.btnNextMonth);
        updateDashboardMonthLabel();

        btnPrevMonth.setOnClickListener(v -> {
            dashboardDisplayCalendar.add(Calendar.MONTH, -1);
            updateDashboardMonthLabel();
            calculateGlobalMonthlyDuesEngine();
        });

        btnNextMonth.setOnClickListener(v -> {
            dashboardDisplayCalendar.add(Calendar.MONTH, 1);
            updateDashboardMonthLabel();
            calculateGlobalMonthlyDuesEngine();
        });
        
        tvHistorySummary = findViewById(R.id.tvHistorySummary);
        tlHistoryTable = findViewById(R.id.tlHistoryTable);

        tabContainerMatrix = findViewById(R.id.tabContainerMatrix);
        tabContainerCollect = findViewById(R.id.tabContainerCollect);
        tabContainerLedger = findViewById(R.id.tabContainerLedger);
        tabContainerAdvances = findViewById(R.id.tabContainerAdvances);

        llRemindersContainer = new LinearLayout(this);
        llRemindersContainer.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams remParams = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        remParams.setMargins(0, 0, 0, 40); 
        llRemindersContainer.setLayoutParams(remParams);

        ViewGroup parentGroup = (ViewGroup) llGlobalSummaryContainer.getParent();
        if(parentGroup != null) {
            int summaryIndex = parentGroup.indexOfChild(llGlobalSummaryContainer);
            parentGroup.addView(llRemindersContainer, summaryIndex);
        }

        float radiusPx = 24 * getResources().getDisplayMetrics().density;
        final PremiumUI.SnakeBorderDrawable globalSnakeDrawable = new PremiumUI.SnakeBorderDrawable(Color.parseColor("#F59E0B"), Color.parseColor("#FFF7ED"), radiusPx);
        llGlobalSummaryContainer.setBackground(globalSnakeDrawable);

        globalSummaryAnimator = android.animation.ValueAnimator.ofFloat(0f, 1f);
        globalSummaryAnimator.setDuration(1600); 
        globalSummaryAnimator.setRepeatCount(android.animation.ValueAnimator.INFINITE);
        globalSummaryAnimator.setInterpolator(new android.view.animation.LinearInterpolator());
        globalSummaryAnimator.addUpdateListener(animation -> {
            globalSnakeDrawable.setAnimationProgress(-(float) animation.getAnimatedValue());
            llGlobalSummaryContainer.postInvalidateOnAnimation();
        });
        globalSummaryAnimator.start();

        TabLayout tabLayout = findViewById(R.id.premiumTabLayout);
        tabLayout.addTab(tabLayout.newTab().setText("Collect"));
        tabLayout.addTab(tabLayout.newTab().setText("Matrix Grid"));
        tabLayout.addTab(tabLayout.newTab().setText("Ledger"));
        tabLayout.addTab(tabLayout.newTab().setText("Advances"));

        tabLayout.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override
            public void onTabSelected(TabLayout.Tab tab) {
                int position = tab.getPosition();
                if (position == 0) {
                    tabContainerCollect.setVisibility(View.VISIBLE);
                    tabContainerMatrix.setVisibility(View.GONE);
                    tabContainerLedger.setVisibility(View.GONE);
                    tabContainerAdvances.setVisibility(View.GONE);
                } else if (position == 1) {
                    tabContainerCollect.setVisibility(View.GONE);
                    tabContainerMatrix.setVisibility(View.VISIBLE);
                    tabContainerLedger.setVisibility(View.GONE);
                    tabContainerAdvances.setVisibility(View.GONE);
                    syncCurrentChitContextFromCloud();
                } else if (position == 2) {
                    tabContainerCollect.setVisibility(View.GONE);
                    tabContainerMatrix.setVisibility(View.GONE);
                    tabContainerLedger.setVisibility(View.VISIBLE);
                    tabContainerAdvances.setVisibility(View.GONE);
                } else {
                    tabContainerCollect.setVisibility(View.GONE);
                    tabContainerMatrix.setVisibility(View.GONE);
                    tabContainerLedger.setVisibility(View.GONE);
                    tabContainerAdvances.setVisibility(View.VISIBLE);
                    refreshAdvancesTable();
                }
            }
            @Override
            public void onTabUnselected(TabLayout.Tab tab) {}
            @Override
            public void onTabReselected(TabLayout.Tab tab) {}
        });

        spChitSelector.setOnItemClickListener((parent, view, position, id) -> {
            LedgerComponents.CloudChitItem selected = (LedgerComponents.CloudChitItem) parent.getItemAtPosition(position);
            if (selected != null) {
                chitId = selected.id;
                syncCurrentChitContextFromCloud();
            }
        });

        spHistoryFilter.setOnItemClickListener((parent, view, position, id) -> {
            String selectedName = parent.getItemAtPosition(position).toString();
            if (selectedName.equals("All Chits")) {
                historyFilterChitId = "ALL";
            } else {
                for (LedgerComponents.CloudChitItem item : globalChitsList) {
                    if (item.name.equals(selectedName)) {
                        historyFilterChitId = item.id;
                        break;
                    }
                }
            }
            refreshTransactionHistory();
        });

        btnToggleMatrixOrientation.setOnClickListener(v -> {
            isMatrixVertical = !isMatrixVertical;
            if (isMatrixVertical) {
                btnToggleMatrixOrientation.setText("View Horizontally (Scroll Right)");
            } else {
                btnToggleMatrixOrientation.setText("View Vertically (Scroll Down)");
            }
            refreshFundMatrixTable();
        });

        btnSelectInstallments.setOnClickListener(v -> dialogEngine.showMultiSelectInstallmentsDialog());
        btnAddInstallment.setOnClickListener(v -> dialogEngine.showConfirmPaymentDialog());

        loadAllDataFromDatabase();
        refreshGlobalNoteCard();
        refreshTransactionHistory();
    }

    public void updateDashboardMonthLabel() {
        if (tvDashboardMonth != null) {
            tvDashboardMonth.setText(new SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(dashboardDisplayCalendar.getTime()));
        }
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.home_menu, menu);
        menu.add(Menu.NONE, 1002, Menu.NONE, "View Full Summary").setShowAsAction(MenuItem.SHOW_AS_ACTION_NEVER);
        menu.add(Menu.NONE, 1001, Menu.NONE, "Add Notes").setShowAsAction(MenuItem.SHOW_AS_ACTION_NEVER);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == R.id.menu_new_chit) { dialogEngine.showNewChitDialog(); return true; }
        if (item.getItemId() == R.id.menu_log_advance) { dialogEngine.showLogAdvanceDialog(); return true; }
        if (item.getItemId() == R.id.menu_delete_chit) { showDeleteChitSelectionDialog(); return true; }
        if (item.getItemId() == 1001) { dialogEngine.showAddNotesDialog(); return true; }
        if (item.getItemId() == 1002) { 
            if (globalChitsList == null || globalChitsList.isEmpty()) {
                Toast.makeText(this, "No Chit Fund groups available.", Toast.LENGTH_SHORT).show();
                return true;
            }
            
            MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(this);
            builder.setTitle("Select Chit Group for Summary");
            
            ScrollView scrollView = new ScrollView(this);
            LinearLayout listLayout = new LinearLayout(this);
            listLayout.setOrientation(LinearLayout.VERTICAL);
            listLayout.setPadding(50, 30, 50, 10);
            scrollView.addView(listLayout);
            
            builder.setView(scrollView);
            builder.setNegativeButton("Cancel", null);
            
            AlertDialog dialog = builder.create();
            
            for (int i = 0; i < globalChitsList.size(); i++) {
                LedgerComponents.CloudChitItem chosenChit = globalChitsList.get(i);
                
                String startStr = globalChitStartDatesCache.get(chosenChit.id);
                String freq = globalChitFrequenciesCache.get(chosenChit.id);
                int maxInst = globalChitInstallmentsCountCache.containsKey(chosenChit.id) ? globalChitInstallmentsCountCache.get(chosenChit.id) : 0;
                
                CharSequence displayTitle = chosenChit.name;
                if (startStr != null && freq != null && maxInst > 0) {
                    displayTitle = getChitNameWithYear(chosenChit.name, startStr, freq, maxInst);
                }
                
                TextView itemView = new TextView(this);
                itemView.setText(displayTitle);
                itemView.setPadding(40, 35, 40, 35);
                itemView.setTextSize(15f);
                itemView.setTextColor(Color.parseColor("#0F172A"));
                itemView.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
                
                android.graphics.drawable.GradientDrawable itemBg = new android.graphics.drawable.GradientDrawable();
                itemBg.setColor(Color.parseColor("#F8FAFC"));
                itemBg.setStroke(2, Color.parseColor("#CBD5E1"));
                itemBg.setCornerRadius(24f);
                itemView.setBackground(itemBg);
                
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                lp.setMargins(0, 0, 0, 24);
                itemView.setLayoutParams(lp);
                
                itemView.setOnClickListener(v -> {
                    generateAndShowSummary(chosenChit.id);
                    dialog.dismiss();
                });
                
                listLayout.addView(itemView);
            }
            
            dialog.show();
            if (dialog.getWindow() != null) {
                dialog.getWindow().setBackgroundDrawableResource(R.drawable.dialog_rounded_window_bg);
            }
            return true; 
        }
        return super.onOptionsItemSelected(item);
    }

    private CharSequence getChitNameWithYear(String baseName, String startStr, String freq, int maxInst) {
        try {
            Date d = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).parse(startStr);
            Calendar startCal = Calendar.getInstance();
            startCal.setTime(d);
            int startYear = startCal.get(Calendar.YEAR);

            Calendar endCal = Calendar.getInstance();
            endCal.setTime(d);
            int idx = maxInst - 1;
            if ("Monthly".equals(freq)) {
                endCal.add(Calendar.MONTH, idx);
            } else if ("Half Yearly".equals(freq)) {
                endCal.add(Calendar.MONTH, idx * 6);
            } else {
                endCal.add(Calendar.DATE, idx * 7);
            }
            int endYear = endCal.get(Calendar.YEAR);

            String yearText;
            if (startYear == endYear) {
                yearText = "  (" + startYear + ")";
            } else {
                yearText = "  (" + startYear + " - " + endYear + ")";
            }

            android.text.SpannableStringBuilder ssb = new android.text.SpannableStringBuilder(baseName);
            int startIdx = ssb.length();
            ssb.append(yearText);
            ssb.setSpan(new android.text.style.ForegroundColorSpan(android.graphics.Color.parseColor("#64748B")), startIdx, ssb.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            ssb.setSpan(new android.text.style.AbsoluteSizeSpan(13, true), startIdx, ssb.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            
            return ssb;

        } catch (Exception e) {
            return baseName; 
        }
    }

    public void generateAndShowSummary(String targetChitId) {
        if (targetChitId == null) return;
        
        String name = "";
        for (LedgerComponents.CloudChitItem item : globalChitsList) {
            if (item.id.equals(targetChitId)) { name = item.name; break; }
        }
        
        if (!globalChitStartDatesCache.containsKey(targetChitId)) return;

        String startStr = globalChitStartDatesCache.get(targetChitId);
        String freq = globalChitFrequenciesCache.get(targetChitId);
        int maxInst = globalChitInstallmentsCountCache.get(targetChitId);
        ArrayList<String> members = globalChitMembersCache.get(targetChitId);
        if (members == null) members = new ArrayList<>();

        double currentMonthChitPending = 0.0;
        double previousArrearsChitPending = 0.0;
        boolean hasMilestoneThisMonth = false;
        int highestPassedOrCurrentStep = 0;

        boolean isUpcomingHalfYearly = false;
        int upcomingStepNumber = 0;

        double calcTotalPlanAmount = 0.0;
        double calcTotalPaidAmount = 0.0;
        int calcPaidInstCount = 0;
        ArrayList<Double> dynamicPlanBreakdown = new ArrayList<>();
        ArrayList<Integer> pendingStepsList = new ArrayList<>();
        ArrayList<Integer> paidStepsList = new ArrayList<>();
        ArrayList<Integer> partialStepsList = new ArrayList<>();
        ArrayList<String> stepDatesList = new ArrayList<>();

        ArrayList<Integer> weeklyStepsThisMonth = new ArrayList<>();
        ArrayList<Integer> activeStepsList = new ArrayList<>();
        int currentWeekStep = -1;

        Calendar todayCal = Calendar.getInstance();
        SimpleDateFormat sdfOut = new SimpleDateFormat("d MMM yyyy", Locale.getDefault());

        try {
            Date d = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).parse(startStr);
            Calendar cal = Calendar.getInstance();

            for (int step = 1; step <= maxInst; step++) {
                int idx = step - 1;
                cal.setTime(d);
                if ("Monthly".equals(freq)) {
                    cal.add(Calendar.MONTH, idx);
                } else if ("Half Yearly".equals(freq)) {
                    cal.add(Calendar.MONTH, idx * 6);
                } else {
                    cal.add(Calendar.DATE, idx * 7);
                }
                stepDatesList.add(sdfOut.format(cal.getTime()));

                boolean isPast = false;
                boolean isCurrent = false;

                int cY = cal.get(Calendar.YEAR);
                int tY = todayCal.get(Calendar.YEAR);
                int cM = cal.get(Calendar.MONTH);
                int tM = todayCal.get(Calendar.MONTH);

                int nextMonthY = tM == Calendar.DECEMBER ? tY + 1 : tY;
                int nextMonthM = tM == Calendar.DECEMBER ? Calendar.JANUARY : tM + 1;

                if (cY == tY && cM == tM) {
                    isCurrent = true;
                    hasMilestoneThisMonth = true;
                    if ("Weekly".equals(freq)) weeklyStepsThisMonth.add(step);
                } else if (cY < tY || (cY == tY && cM < tM)) {
                    isPast = true;
                } else if ("Half Yearly".equals(freq) && cY == nextMonthY && cM == nextMonthM) {
                    isUpcomingHalfYearly = true;
                    upcomingStepNumber = step;
                }

                // Identify the exact current week step (or current month step for non-weekly plans)
                if ("Weekly".equals(freq)) {
                    int cW = cal.get(Calendar.WEEK_OF_YEAR);
                    int tW = todayCal.get(Calendar.WEEK_OF_YEAR);
                    long diffDays = Math.abs(cal.getTimeInMillis() - todayCal.getTimeInMillis()) / (24L * 60 * 60 * 1000);
                    if (cW == tW && diffDays <= 7) {
                        currentWeekStep = step;
                    }
                } else if (isCurrent) {
                    currentWeekStep = step;
                }

                if (isCurrent || isPast) highestPassedOrCurrentStep = step;
                if (isCurrent) activeStepsList.add(step);

                double stepExpectedTotal = 0.0;
                double stepPaidTotal = 0.0;
                boolean stepIsPending = false;

                for (String mName : members) {
                    double stepAmt = getSpecificCachedMemberInstallmentAmount(targetChitId, mName, step);
                    stepExpectedTotal += stepAmt;

                    String payKey = targetChitId.trim() + "_" + mName.trim() + "_" + step;
                    double paidAmt = globalPaymentsCache.containsKey(payKey) ? globalPaymentsCache.get(payKey) : 0.0;
                    stepPaidTotal += paidAmt;

                    if (paidAmt < stepAmt) {
                        double pendingForThisStep = stepAmt - paidAmt;
                        if (isCurrent || isPast) stepIsPending = true;
                        if (isCurrent) currentMonthChitPending += pendingForThisStep;
                        else if (isPast) previousArrearsChitPending += pendingForThisStep;
                    }

                    calcTotalPaidAmount += paidAmt;
                    if (paidAmt >= stepAmt && stepAmt > 0) calcPaidInstCount++;
                }

                dynamicPlanBreakdown.add(stepExpectedTotal);
                calcTotalPlanAmount += stepExpectedTotal;
                if (stepIsPending) pendingStepsList.add(step);

                if (!members.isEmpty() && stepExpectedTotal > 0 && stepPaidTotal >= stepExpectedTotal) {
                    paidStepsList.add(step);
                } else if (stepPaidTotal > 0) {
                    partialStepsList.add(step);
                }
            }
        } catch (Exception ignored) {}


        double totalChitOutstanding = currentMonthChitPending + previousArrearsChitPending;
        android.text.SpannableStringBuilder instSpannable = new android.text.SpannableStringBuilder();

        if ("Weekly".equals(freq) && !weeklyStepsThisMonth.isEmpty()) {
            for(int i=0; i < weeklyStepsThisMonth.size(); i++) {
                int currentStep = weeklyStepsThisMonth.get(i);
                instSpannable.append("#").append(String.valueOf(currentStep));
                if(i < weeklyStepsThisMonth.size() - 1) instSpannable.append(", ");
            }
        } else {
            if (highestPassedOrCurrentStep == maxInst && previousArrearsChitPending == 0 && currentMonthChitPending == 0) {
                 instSpannable.append("COMPLETED 🎉");
                 instSpannable.setSpan(new android.text.style.ForegroundColorSpan(Color.parseColor("#15803D")), 0, instSpannable.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            } else {
                int displayInstNumber = hasMilestoneThisMonth ? highestPassedOrCurrentStep : Math.min(highestPassedOrCurrentStep + 1, maxInst);
                instSpannable.append("#").append(String.valueOf(displayInstNumber));
            }
        }

        final double totalAdvancesTaken = globalChitTotalAdvancesCache.containsKey(targetChitId) ? globalChitTotalAdvancesCache.get(targetChitId) : 0.0;
        
        ArrayList<String> advanceLogsList = new ArrayList<>();
        for (String mName : members) {
            String advKey = targetChitId + "_" + mName;
            if (globalAdvanceStartCache.containsKey(advKey)) {
                int aStep = globalAdvanceStartCache.get(advKey);
                String aDate = globalAdvanceDateCache.containsKey(advKey) ? globalAdvanceDateCache.get(advKey) : "Unknown Date";
                advanceLogsList.add(mName + " took Advance at Step #" + aStep + " on " + aDate);
            }
        }

        final int targetRemainingInstCount = (maxInst * members.size()) - calcPaidInstCount; 
        
        CharSequence finalDisplayName = getChitNameWithYear(name, startStr, freq, maxInst);
        
        PremiumUI.showPremiumChitSummaryDialog(this,
            finalDisplayName, startStr, freq, maxInst, instSpannable.toString(),
            members, currentMonthChitPending, previousArrearsChitPending, totalChitOutstanding, totalAdvancesTaken,
            dynamicPlanBreakdown, pendingStepsList, calcTotalPlanAmount, calcTotalPaidAmount,
            (calcTotalPlanAmount - calcTotalPaidAmount), advanceLogsList, calcPaidInstCount, targetRemainingInstCount,
            activeStepsList, paidStepsList, partialStepsList, currentWeekStep, stepDatesList
        );

    }

    public void triggerSafeUIRefresh() {
        if (globalChitsList.isEmpty()) return; 

        if (chitId == null) {
            chitId = globalChitsList.get(0).id;
            spChitSelector.setText(globalChitsList.get(0).name, false);
        }

        calculateGlobalMonthlyDuesEngine();
        syncCurrentChitContextFromCloud();
    }

    // THE HEART OF THE OFFLINE APP: Instantly loads all data from internal SQLite memory
    public void loadAllDataFromDatabase() {
        globalChitsList.clear();
        globalChitStartDatesCache.clear();
        globalChitFrequenciesCache.clear();
        globalChitInstallmentsCountCache.clear();
        globalChitAmountsCache.clear();
        
        Cursor cChits = dbHelper.getReadableDatabase().rawQuery("SELECT * FROM chits", null);
        while (cChits.moveToNext()) {
            String id = String.valueOf(cChits.getLong(cChits.getColumnIndexOrThrow("id")));
            String name = cChits.getString(cChits.getColumnIndexOrThrow("name"));
            globalChitsList.add(new LedgerComponents.CloudChitItem(id, name));
            globalChitStartDatesCache.put(id, cChits.getString(cChits.getColumnIndexOrThrow("start_date")));
            globalChitFrequenciesCache.put(id, cChits.getString(cChits.getColumnIndexOrThrow("frequency")));
            globalChitInstallmentsCountCache.put(id, cChits.getInt(cChits.getColumnIndexOrThrow("installments")));
            
            String amountsStr = cChits.getString(cChits.getColumnIndexOrThrow("amounts"));
            ArrayList<Double> amountsList = new ArrayList<>();
            if (amountsStr != null && !amountsStr.isEmpty()) {
                for (String s : amountsStr.split(",")) {
                    try { amountsList.add(Double.parseDouble(s)); } catch (Exception e) {}
                }
            }
            globalChitAmountsCache.put(id, amountsList);
        }
        cChits.close();

        globalChitMembersCache.clear();
        Cursor cMem = dbHelper.getReadableDatabase().rawQuery("SELECT * FROM members", null);
        while(cMem.moveToNext()){
            String cId = cMem.getString(cMem.getColumnIndexOrThrow("chit_id"));
            String name = cMem.getString(cMem.getColumnIndexOrThrow("name"));
            if (cId != null && name != null) {
                if (!globalChitMembersCache.containsKey(cId)) globalChitMembersCache.put(cId, new ArrayList<>());
                globalChitMembersCache.get(cId).add(name.trim());
            }
        }
        cMem.close();

        globalAdvanceStartCache.clear();
        globalAdvanceRateCache.clear();
        globalAdvanceDateCache.clear();
        globalChitTotalAdvancesCache.clear();
        Cursor cAdv = dbHelper.getReadableDatabase().rawQuery("SELECT * FROM advances", null);
        while(cAdv.moveToNext()){
            String cId = cAdv.getString(cAdv.getColumnIndexOrThrow("chit_id"));
            String mName = cAdv.getString(cAdv.getColumnIndexOrThrow("member_name"));
            int instNum = cAdv.getInt(cAdv.getColumnIndexOrThrow("installment_num"));
            double newAmt = cAdv.getDouble(cAdv.getColumnIndexOrThrow("new_amount"));
            double advAmount = cAdv.getDouble(cAdv.getColumnIndexOrThrow("advance_amount"));
            String date = cAdv.getString(cAdv.getColumnIndexOrThrow("date"));
            
            if (cId != null && mName != null) {
                String compositeKey = cId.trim() + "_" + mName.trim();
                globalAdvanceStartCache.put(compositeKey, instNum);
                globalAdvanceRateCache.put(compositeKey, newAmt);
                globalAdvanceDateCache.put(compositeKey, date); 
                globalChitTotalAdvancesCache.put(cId.trim(), globalChitTotalAdvancesCache.getOrDefault(cId.trim(), 0.0) + advAmount);
            }
        }
        cAdv.close();

        globalPaymentsCache.clear();
        Cursor cPay = dbHelper.getReadableDatabase().rawQuery("SELECT * FROM payments", null);
        while(cPay.moveToNext()){
            String cId = cPay.getString(cPay.getColumnIndexOrThrow("chit_id"));
            String mName = cPay.getString(cPay.getColumnIndexOrThrow("member_name"));
            int instNum = cPay.getInt(cPay.getColumnIndexOrThrow("installment_num"));
            double amt = cPay.getDouble(cPay.getColumnIndexOrThrow("amount"));
            
            if (cId != null && mName != null) {
                String compositeKey = cId.trim() + "_" + mName.trim() + "_" + instNum;
                double currentSum = globalPaymentsCache.containsKey(compositeKey) ? globalPaymentsCache.get(compositeKey) : 0.0;
                globalPaymentsCache.put(compositeKey, currentSum + amt);
            }
        }
        cPay.close();
        
        rebuildGlobalDropdownsUI();
        triggerSafeUIRefresh();
    }


    private void rebuildGlobalDropdownsUI() {
        ArrayList<String> filterOptions = new ArrayList<>();
        filterOptions.add("All Chits");
        for (LedgerComponents.CloudChitItem item : globalChitsList) filterOptions.add(item.name);
        spHistoryFilter.setAdapter(new ArrayAdapter<>(this, R.layout.list_item_premium, filterOptions));

        ArrayAdapter<LedgerComponents.CloudChitItem> adapter = new ArrayAdapter<>(this, R.layout.list_item_premium, globalChitsList);
        spChitSelector.setAdapter(adapter);

        if (!globalChitsList.isEmpty() && chitId == null) {
            spChitSelector.setText(globalChitsList.get(0).name, false);
            chitId = globalChitsList.get(0).id;
        }
    }

        public int getAdvancePlanCount(String targetChitId, int year, int month) {
        if (targetChitId == null) return 0;
        android.content.SharedPreferences prefs = getSharedPreferences("ChitPrefs", Context.MODE_PRIVATE);
        return prefs.getInt("adv_plan_" + targetChitId.trim() + "_" + year + "_" + month, 0);
    }

    public void setAdvancePlanCount(String targetChitId, int year, int month, int count) {
        if (targetChitId == null) return;
        android.content.SharedPreferences prefs = getSharedPreferences("ChitPrefs", Context.MODE_PRIVATE);
        prefs.edit().putInt("adv_plan_" + targetChitId.trim() + "_" + year + "_" + month, Math.max(0, count)).apply();
        calculateGlobalMonthlyDuesEngine();
    }

    public void clearAllAdvancePlansForMonth(int year, int month) {
        android.content.SharedPreferences prefs = getSharedPreferences("ChitPrefs", Context.MODE_PRIVATE);
        android.content.SharedPreferences.Editor editor = prefs.edit();
        for (LedgerComponents.CloudChitItem item : globalChitsList) {
            editor.remove("adv_plan_" + item.id.trim() + "_" + year + "_" + month);
        }
        editor.apply();
        calculateGlobalMonthlyDuesEngine();
    }

        private void calculateGlobalMonthlyDuesEngine() {
        tlGlobalSummaryTable.removeAllViews();
        llRemindersContainer.removeAllViews();
        dashboardChitSummaries.clear();
        if (globalChitsList.isEmpty()) return;

        java.util.Collections.sort(globalChitsList, (c1, c2) -> {
            String f1 = globalChitFrequenciesCache.containsKey(c1.id) ? globalChitFrequenciesCache.get(c1.id) : "";
            String f2 = globalChitFrequenciesCache.containsKey(c2.id) ? globalChitFrequenciesCache.get(c2.id) : "";

            int w1 = "Weekly".equals(f1) ? 1 : ("Monthly".equals(f1) ? 2 : ("Half Yearly".equals(f1) ? 3 : 4));
            int w2 = "Weekly".equals(f2) ? 1 : ("Monthly".equals(f2) ? 2 : ("Half Yearly".equals(f2) ? 3 : 4));

            return Integer.compare(w1, w2);
        });

        android.graphics.drawable.GradientDrawable rowLine = new android.graphics.drawable.GradientDrawable();
        rowLine.setColor(Color.parseColor("#E2E8F0"));
        rowLine.setSize(2, 2);
        tlGlobalSummaryTable.setShowDividers(TableLayout.SHOW_DIVIDER_MIDDLE);
        tlGlobalSummaryTable.setDividerDrawable(rowLine);

        TableRow header = new TableRow(this);
        header.setBackgroundResource(R.drawable.table_header_bg);
        header.setPadding(4, 12, 4, 12);

        String[] headers = {
            "Chit Group Name",
            "Current Month Inst.",
            "Advance Inst.",
            "Current Month Pending",
            "Previous Pending",
            "Advance Due",
            "Total Payable"
        };
        for (String col : headers) {
            TextView tv = new TextView(this);
            tv.setText(col);
            tv.setPadding(20, 12, 20, 12);
            tv.setTextColor(Color.WHITE);
            tv.setTextSize(13);
            tv.setTypeface(null, Typeface.BOLD);
            tv.setGravity(col.equals("Chit Group Name") ? Gravity.START : Gravity.CENTER);
            header.addView(tv);
        }
        tlGlobalSummaryTable.addView(header);

        double aggregateCurrentPending = 0.0;
        double aggregatePreviousPending = 0.0;
        double aggregateAdvancePending = 0.0;
        int aggregateAdvanceCount = 0;

        Calendar todayCal = (Calendar) dashboardDisplayCalendar.clone();
        final int displayYear = todayCal.get(Calendar.YEAR);
        final int displayMonth = todayCal.get(Calendar.MONTH);

        for (LedgerComponents.CloudChitItem item : globalChitsList) {
            String id = item.id;
            if (!globalChitStartDatesCache.containsKey(id)) continue;

            String startStr = globalChitStartDatesCache.get(id);
            String freq = globalChitFrequenciesCache.get(id);
            int maxInst = globalChitInstallmentsCountCache.get(id);
            ArrayList<String> members = globalChitMembersCache.get(id);
            if (members == null) members = new ArrayList<>();

            int savedAdvCount = getAdvancePlanCount(id, displayYear, displayMonth);

            double currentMonthChitPending = 0.0;
            double previousArrearsChitPending = 0.0;
            double advanceChitPending = 0.0;
            boolean hasMilestoneThisMonth = false;
            int highestPassedOrCurrentStep = 0;

            boolean isUpcomingHalfYearly = false;
            int upcomingStepNumber = 0;
            double upcomingExpectedTotal = 0.0;

            ArrayList<Integer> pendingStepsList = new ArrayList<>();
            ArrayList<Integer> weeklyStepsThisMonth = new ArrayList<>();
            ArrayList<Integer> selectedAdvanceStepsList = new ArrayList<>();
            ArrayList<Integer> extraPaidFutureStepsList = new ArrayList<>();

            try {
                Date d = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).parse(startStr);
                Calendar cal = Calendar.getInstance();

                for (int step = 1; step <= maxInst; step++) {
                    int idx = step - 1;
                    cal.setTime(d);
                    if ("Monthly".equals(freq)) {
                        cal.add(Calendar.MONTH, idx);
                    } else if ("Half Yearly".equals(freq)) {
                        cal.add(Calendar.MONTH, idx * 6);
                    } else {
                        cal.add(Calendar.DATE, idx * 7);
                    }

                    boolean isPast = false;
                    boolean isCurrent = false;

                    int cY = cal.get(Calendar.YEAR);
                    int cM = cal.get(Calendar.MONTH);

                    int nextMonthY = displayMonth == Calendar.DECEMBER ? displayYear + 1 : displayYear;
                    int nextMonthM = displayMonth == Calendar.DECEMBER ? Calendar.JANUARY : displayMonth + 1;

                    if (cY == displayYear && cM == displayMonth) {
                        isCurrent = true;
                        hasMilestoneThisMonth = true;
                        if ("Weekly".equals(freq)) {
                            weeklyStepsThisMonth.add(step);
                        }
                    } else if (cY < displayYear || (cY == displayYear && cM < displayMonth)) {
                        isPast = true;
                    } else if ("Half Yearly".equals(freq) && cY == nextMonthY && cM == nextMonthM) {
                        isUpcomingHalfYearly = true;
                        upcomingStepNumber = step;
                    }

                    if (isCurrent || isPast) {
                        highestPassedOrCurrentStep = step;
                    }

                    boolean isFuture = (!isCurrent && !isPast);
                    int futureOffset = isFuture ? (step - highestPassedOrCurrentStep) : 0;
                    boolean isSelectedAdvance = (isFuture && futureOffset >= 1 && futureOffset <= savedAdvCount);
                    if (isSelectedAdvance) {
                        selectedAdvanceStepsList.add(step);
                    }

                    boolean stepIsPending = false;
                    boolean futureStepHasPayment = false;
                    boolean futureStepFullyPaid = !members.isEmpty();

                    for (String mName : members) {
                        double stepAmt = getSpecificCachedMemberInstallmentAmount(id, mName, step);
                        String payKey = id.trim() + "_" + mName.trim() + "_" + step;
                        double paidAmt = globalPaymentsCache.containsKey(payKey) ? globalPaymentsCache.get(payKey) : 0.0;

                        if (isFuture && paidAmt > 0) futureStepHasPayment = true;
                        if (isFuture && (stepAmt <= 0 || paidAmt < stepAmt)) futureStepFullyPaid = false;

                        if (paidAmt < stepAmt) {
                            double pendingForThisStep = stepAmt - paidAmt;
                            if (isCurrent || isPast || isSelectedAdvance) stepIsPending = true;

                            if (isCurrent) {
                                currentMonthChitPending += pendingForThisStep;
                            } else if (isPast) {
                                previousArrearsChitPending += pendingForThisStep;
                            } else if (isSelectedAdvance) {
                                advanceChitPending += pendingForThisStep;
                            }

                            if (isUpcomingHalfYearly && step == upcomingStepNumber) {
                                stepIsPending = true;
                                upcomingExpectedTotal += pendingForThisStep;
                            }
                        }
                    }

                    if (isFuture && !isSelectedAdvance && futureStepHasPayment && futureStepFullyPaid) {
                        extraPaidFutureStepsList.add(step);
                    }

                    if (isUpcomingHalfYearly && step == upcomingStepNumber && !stepIsPending) {
                        isUpcomingHalfYearly = false;
                        upcomingExpectedTotal = 0.0;
                    }

                    if (stepIsPending) {
                        pendingStepsList.add(step);
                    }
                }
            } catch (Exception ignored) {}

            boolean isPureReminder = (!hasMilestoneThisMonth && previousArrearsChitPending == 0 && isUpcomingHalfYearly && savedAdvCount == 0);

            if (isPureReminder) {
                LinearLayout reminderCard = new LinearLayout(this);
                reminderCard.setOrientation(LinearLayout.HORIZONTAL);
                reminderCard.setPadding(50, 40, 50, 50);
                reminderCard.setGravity(Gravity.CENTER_VERTICAL);

                android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
                bg.setColor(Color.parseColor("#FEF3C7"));
                bg.setCornerRadius(32f);
                reminderCard.setBackground(bg);

                LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                cardParams.setMargins(50, 10, 50, 15);
                reminderCard.setLayoutParams(cardParams);

                TextView icon = new TextView(this);
                icon.setText("⚠️");
                icon.setTextSize(16);
                icon.setPadding(0, 0, 20, 0);
                icon.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                reminderCard.addView(icon);

                TextView msg = new TextView(this);
                android.text.SpannableStringBuilder ssb = new android.text.SpannableStringBuilder();

                ssb.append("YOU HAVE A HALF-YEARLY INSTALLMENT OF ");
                int startIdx = ssb.length();
                ssb.append("₹").append(String.format(Locale.getDefault(), "%,.0f", upcomingExpectedTotal));
                ssb.setSpan(new android.text.style.StyleSpan(Typeface.BOLD), startIdx, ssb.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                ssb.setSpan(new android.text.style.ForegroundColorSpan(Color.parseColor("#15803D")), startIdx, ssb.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);

                ssb.append(" DUE NEXT MONTH FOR ");
                startIdx = ssb.length();
                ssb.append(item.name.toUpperCase(Locale.getDefault()));
                ssb.setSpan(new android.text.style.StyleSpan(Typeface.BOLD), startIdx, ssb.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                ssb.setSpan(new android.text.style.ForegroundColorSpan(Color.parseColor("#15803D")), startIdx, ssb.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);

                ssb.append(". (INSTALLMENT NO. ");
                startIdx = ssb.length();
                ssb.append("#").append(String.valueOf(upcomingStepNumber));
                ssb.setSpan(new android.text.style.StyleSpan(Typeface.BOLD), startIdx, ssb.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                ssb.append(")");

                msg.setText(ssb);
                msg.setTextColor(Color.parseColor("#B45309"));
                msg.setTextSize(12f);
                msg.setTypeface(Typeface.MONOSPACE);
                msg.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

                reminderCard.addView(msg);
                llRemindersContainer.addView(reminderCard);
                continue;
            }

            if (!hasMilestoneThisMonth && previousArrearsChitPending == 0 && savedAdvCount == 0) {
                continue;
            }

            int remainingFutureSteps = Math.max(0, maxInst - highestPassedOrCurrentStep);
            int effectiveAdvCount = Math.min(savedAdvCount, remainingFutureSteps);
            double totalChitPayable = currentMonthChitPending + previousArrearsChitPending + advanceChitPending;

            dashboardChitSummaries.add(new DashboardChitSummary(
                id,
                item.name,
                currentMonthChitPending,
                previousArrearsChitPending,
                advanceChitPending,
                totalChitPayable,
                effectiveAdvCount
            ));
            

            aggregateCurrentPending += currentMonthChitPending;
            aggregatePreviousPending += previousArrearsChitPending;
            aggregateAdvancePending += advanceChitPending;
            aggregateAdvanceCount += effectiveAdvCount;

            android.text.SpannableStringBuilder instSpannable = new android.text.SpannableStringBuilder();

            if ("Weekly".equals(freq) && !weeklyStepsThisMonth.isEmpty()) {
                for (int i = 0; i < weeklyStepsThisMonth.size(); i++) {
                    int currentStep = weeklyStepsThisMonth.get(i);
                    String stepStr = "#" + currentStep;

                    int startIdx = instSpannable.length();
                    instSpannable.append(stepStr);
                    int endIdx = instSpannable.length();

                    if (!pendingStepsList.contains(currentStep)) {
                        instSpannable.setSpan(new android.text.style.ForegroundColorSpan(Color.parseColor("#15803D")), startIdx, endIdx, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                        instSpannable.setSpan(new android.text.style.StyleSpan(Typeface.BOLD), startIdx, endIdx, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                    }
                    if (i < weeklyStepsThisMonth.size() - 1) {
                        instSpannable.append(", ");
                    }
                }
            } else {
                int displayInstNumber = hasMilestoneThisMonth ? highestPassedOrCurrentStep : Math.min(highestPassedOrCurrentStep + 1, maxInst);
                instSpannable.append("#").append(String.valueOf(displayInstNumber));

                boolean isStepActiveOrPast = displayInstNumber <= highestPassedOrCurrentStep;
                if (!pendingStepsList.contains(displayInstNumber) && isStepActiveOrPast) {
                    instSpannable.setSpan(new android.text.style.ForegroundColorSpan(Color.parseColor("#15803D")), 0, instSpannable.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                    instSpannable.setSpan(new android.text.style.StyleSpan(Typeface.BOLD), 0, instSpannable.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                }
            }

            // Show selected advance steps below current month steps
            if (!selectedAdvanceStepsList.isEmpty()) {
                int lblStart = instSpannable.length();
                instSpannable.append("\n+Adv: ");
                instSpannable.setSpan(new android.text.style.ForegroundColorSpan(Color.parseColor("#4338CA")), lblStart, instSpannable.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                instSpannable.setSpan(new android.text.style.AbsoluteSizeSpan(11, true), lblStart, instSpannable.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);

                for (int i = 0; i < selectedAdvanceStepsList.size(); i++) {
                    int advStep = selectedAdvanceStepsList.get(i);
                    int sStart = instSpannable.length();
                    instSpannable.append("#").append(String.valueOf(advStep));
                    int sEnd = instSpannable.length();

                    int color = pendingStepsList.contains(advStep) ? Color.parseColor("#4338CA") : Color.parseColor("#15803D");
                    instSpannable.setSpan(new android.text.style.ForegroundColorSpan(color), sStart, sEnd, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                    instSpannable.setSpan(new android.text.style.StyleSpan(Typeface.BOLD), sStart, sEnd, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                    instSpannable.setSpan(new android.text.style.AbsoluteSizeSpan(11, true), sStart, sEnd, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);

                    if (i < selectedAdvanceStepsList.size() - 1) {
                        instSpannable.append(", ");
                    }
                }
            } else if (!extraPaidFutureStepsList.isEmpty()) {
                // Show already-paid future steps even if stepper is at 0
                int lblStart = instSpannable.length();
                instSpannable.append("\nAdv Paid: ");
                for (int i = 0; i < extraPaidFutureStepsList.size(); i++) {
                    instSpannable.append("#").append(String.valueOf(extraPaidFutureStepsList.get(i)));
                    if (i < extraPaidFutureStepsList.size() - 1) instSpannable.append(", ");
                }
                instSpannable.setSpan(new android.text.style.ForegroundColorSpan(Color.parseColor("#15803D")), lblStart, instSpannable.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                instSpannable.setSpan(new android.text.style.StyleSpan(Typeface.BOLD), lblStart, instSpannable.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                instSpannable.setSpan(new android.text.style.AbsoluteSizeSpan(11, true), lblStart, instSpannable.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }

            TableRow row = new TableRow(this);
            row.setPadding(4, 10, 4, 10);
            row.setBackgroundColor(Color.parseColor("#FFF7ED"));

            // Col 1: Chit Group Name
            TextView tvName = new TextView(this);
            tvName.setText(item.name);
            tvName.setPadding(20, 12, 20, 12);
            tvName.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
            if (previousArrearsChitPending > 0) {
                tvName.setTextColor(Color.parseColor("#DC2626"));
            } else if (currentMonthChitPending > 0) {
                tvName.setTextColor(Color.parseColor("#0F172A"));
            } else if (advanceChitPending > 0) {
                tvName.setTextColor(Color.parseColor("#4338CA"));
            } else {
                tvName.setTextColor(Color.parseColor("#15803D"));
            }
            tvName.setOnClickListener(v -> generateAndShowSummary(id));

            final String longPressChitId = id;
            View.OnLongClickListener multiSelectTrigger = v -> {
                showMultiSelectChitTotalDialog(longPressChitId);
                return true;
            };
            tvName.setOnLongClickListener(multiSelectTrigger);
            row.setOnLongClickListener(multiSelectTrigger);

            row.addView(tvName);

            // Col 2: Current Month & Advance Installments
            TextView tvInst = new TextView(this);
            tvInst.setText(instSpannable);
            tvInst.setPadding(20, 12, 20, 12);
            tvInst.setGravity(Gravity.CENTER);
            tvInst.setTextColor(Color.parseColor("#475569"));
            tvInst.setTypeface(Typeface.MONOSPACE);
            row.addView(tvInst);

            // Col 3: Universal Advance Stepper (Works for Weekly, Monthly, Half Yearly)
            LinearLayout advStepperLayout = new LinearLayout(this);
            advStepperLayout.setOrientation(LinearLayout.HORIZONTAL);
            advStepperLayout.setGravity(Gravity.CENTER);
            advStepperLayout.setPadding(12, 8, 12, 8);

            if (remainingFutureSteps > 0) {
                final String targetChitId = id;
                final int currentAdvCount = effectiveAdvCount;
                final int maxFutureSteps = remainingFutureSteps;

                TextView btnMinus = new TextView(this);
                btnMinus.setText(" − ");
                btnMinus.setTextSize(14);
                btnMinus.setTypeface(null, Typeface.BOLD);
                btnMinus.setPadding(16, 6, 16, 6);
                btnMinus.setTextColor(currentAdvCount > 0 ? Color.parseColor("#0F172A") : Color.parseColor("#CBD5E1"));
                android.graphics.drawable.GradientDrawable minusBg = new android.graphics.drawable.GradientDrawable();
                minusBg.setColor(currentAdvCount > 0 ? Color.parseColor("#E2E8F0") : Color.parseColor("#F1F5F9"));
                minusBg.setCornerRadius(14f);
                btnMinus.setBackground(minusBg);
                btnMinus.setOnClickListener(v -> {
                    if (currentAdvCount > 0) {
                        setAdvancePlanCount(targetChitId, displayYear, displayMonth, currentAdvCount - 1);
                    }
                });

                TextView tvAdvCount = new TextView(this);
                tvAdvCount.setText(currentAdvCount > 0 ? (" +" + currentAdvCount + " ") : " 0 ");
                tvAdvCount.setTextSize(13);
                tvAdvCount.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
                tvAdvCount.setPadding(12, 6, 12, 6);
                tvAdvCount.setTextColor(currentAdvCount > 0 ? Color.parseColor("#4338CA") : Color.parseColor("#64748B"));

                TextView btnPlus = new TextView(this);
                btnPlus.setText(" + ");
                btnPlus.setTextSize(14);
                btnPlus.setTypeface(null, Typeface.BOLD);
                btnPlus.setPadding(16, 6, 16, 6);
                btnPlus.setTextColor(currentAdvCount < maxFutureSteps ? Color.WHITE : Color.parseColor("#94A3B8"));
                android.graphics.drawable.GradientDrawable plusBg = new android.graphics.drawable.GradientDrawable();
                plusBg.setColor(currentAdvCount < maxFutureSteps ? Color.parseColor("#4338CA") : Color.parseColor("#F1F5F9"));
                plusBg.setCornerRadius(14f);
                btnPlus.setBackground(plusBg);
                btnPlus.setOnClickListener(v -> {
                    if (currentAdvCount < maxFutureSteps) {
                        setAdvancePlanCount(targetChitId, displayYear, displayMonth, currentAdvCount + 1);
                    } else {
                        Toast.makeText(MainActivity.this, "All remaining installments are already included!", Toast.LENGTH_SHORT).show();
                    }
                });

                advStepperLayout.addView(btnMinus);
                advStepperLayout.addView(tvAdvCount);
                advStepperLayout.addView(btnPlus);
            } else {
                TextView tvFinal = new TextView(this);
                tvFinal.setText("Final");
                tvFinal.setTextSize(12);
                tvFinal.setTextColor(Color.parseColor("#94A3B8"));
                advStepperLayout.addView(tvFinal);
            }
            row.addView(advStepperLayout);

            // Col 4: Current Month Pending
            TextView tvCur = new TextView(this);
            tvCur.setText("₹" + String.format(Locale.getDefault(), "%,.1f", currentMonthChitPending));
            tvCur.setPadding(20, 12, 20, 12);
            tvCur.setGravity(Gravity.CENTER);
            tvCur.setTextColor(Color.parseColor("#1E293B"));
            row.addView(tvCur);

            // Col 5: Previous Pending
            TextView tvPrev = new TextView(this);
            tvPrev.setText("₹" + String.format(Locale.getDefault(), "%,.1f", previousArrearsChitPending));
            tvPrev.setPadding(20, 12, 20, 12);
            tvPrev.setGravity(Gravity.CENTER);
            tvPrev.setTextColor(previousArrearsChitPending > 0 ? Color.parseColor("#DC2626") : Color.parseColor("#64748B"));
            if (previousArrearsChitPending > 0) tvPrev.setTypeface(null, Typeface.BOLD);
            row.addView(tvPrev);

            // Col 6: Advance Due
            TextView tvAdvDue = new TextView(this);
            tvAdvDue.setText("₹" + String.format(Locale.getDefault(), "%,.1f", advanceChitPending));
            tvAdvDue.setPadding(20, 12, 20, 12);
            tvAdvDue.setGravity(Gravity.CENTER);
            tvAdvDue.setTextColor(advanceChitPending > 0 ? Color.parseColor("#4338CA") : Color.parseColor("#64748B"));
            if (advanceChitPending > 0) tvAdvDue.setTypeface(null, Typeface.BOLD);
            row.addView(tvAdvDue);

            // Col 7: Total Payable (Current + Previous + Advance)
            TextView tvTot = new TextView(this);
            tvTot.setText("₹" + String.format(Locale.getDefault(), "%,.1f", totalChitPayable));
            tvTot.setPadding(20, 12, 20, 12);
            tvTot.setGravity(Gravity.CENTER);
            tvTot.setTextColor(Color.parseColor("#0F172A"));
            tvTot.setTypeface(null, Typeface.BOLD);
            row.addView(tvTot);

            tlGlobalSummaryTable.addView(row);
        }

        // GRAND TOTALS FOOTER ROW
        TableRow footerRow = new TableRow(this);
        footerRow.setBackgroundResource(R.drawable.table_footer_bg);
        footerRow.setPadding(4, 12, 4, 12);

        TextView tvTotalLbl = new TextView(this);
        tvTotalLbl.setText("GRAND TOTALS");
        tvTotalLbl.setPadding(20, 12, 20, 12);
        tvTotalLbl.setTextColor(Color.parseColor("#0F172A"));
        tvTotalLbl.setTypeface(null, Typeface.BOLD);
        footerRow.addView(tvTotalLbl);

        TextView tvEmpty = new TextView(this);
        tvEmpty.setText("-");
        tvEmpty.setPadding(20, 12, 20, 12);
        tvEmpty.setGravity(Gravity.CENTER);
        tvEmpty.setTextColor(Color.TRANSPARENT);
        footerRow.addView(tvEmpty);

        TextView tvResetAdv = new TextView(this);
        tvResetAdv.setPadding(16, 10, 16, 10);
        tvResetAdv.setGravity(Gravity.CENTER);
        if (aggregateAdvanceCount > 0) {
            tvResetAdv.setText("Reset (+" + aggregateAdvanceCount + ")");
            tvResetAdv.setTextSize(12);
            tvResetAdv.setTextColor(Color.parseColor("#4338CA"));
            tvResetAdv.setTypeface(null, Typeface.BOLD);
            tvResetAdv.setOnClickListener(v -> clearAllAdvancePlansForMonth(displayYear, displayMonth));
        } else {
            tvResetAdv.setText("-");
            tvResetAdv.setTextColor(Color.parseColor("#94A3B8"));
        }
        footerRow.addView(tvResetAdv);

        TextView tvSumCur = new TextView(this);
        tvSumCur.setText("₹" + String.format(Locale.getDefault(), "%,.1f", aggregateCurrentPending));
        tvSumCur.setPadding(20, 12, 20, 12);
        tvSumCur.setGravity(Gravity.CENTER);
        tvSumCur.setTextColor(Color.parseColor("#15803D"));
        tvSumCur.setTypeface(null, Typeface.BOLD);
        footerRow.addView(tvSumCur);

        TextView tvSumPrev = new TextView(this);
        tvSumPrev.setText("₹" + String.format(Locale.getDefault(), "%,.1f", aggregatePreviousPending));
        tvSumPrev.setPadding(20, 12, 20, 12);
        tvSumPrev.setGravity(Gravity.CENTER);
        tvSumPrev.setTextColor(Color.parseColor("#B91C1C"));
        tvSumPrev.setTypeface(null, Typeface.BOLD);
        footerRow.addView(tvSumPrev);

        TextView tvSumAdv = new TextView(this);
        tvSumAdv.setText("₹" + String.format(Locale.getDefault(), "%,.1f", aggregateAdvancePending));
        tvSumAdv.setPadding(20, 12, 20, 12);
        tvSumAdv.setGravity(Gravity.CENTER);
        tvSumAdv.setTextColor(Color.parseColor("#4338CA"));
        tvSumAdv.setTypeface(null, Typeface.BOLD);
        footerRow.addView(tvSumAdv);

        double grandPayable = aggregateCurrentPending + aggregatePreviousPending + aggregateAdvancePending;
        TextView tvSumGrand = new TextView(this);
        tvSumGrand.setText("₹" + String.format(Locale.getDefault(), "%,.1f", grandPayable));
        tvSumGrand.setPadding(20, 12, 20, 12);
        tvSumGrand.setGravity(Gravity.CENTER);
        tvSumGrand.setTextColor(Color.parseColor("#0F172A"));
        tvSumGrand.setTypeface(null, Typeface.BOLD);
        footerRow.addView(tvSumGrand);

        tlGlobalSummaryTable.addView(footerRow);
    }

        public void showMultiSelectChitTotalDialog(String initialSelectedChitId) {
        if (dashboardChitSummaries.isEmpty()) {
            Toast.makeText(this, "No active Chit Funds for this month.", Toast.LENGTH_SHORT).show();
            return;
        }

        float density = getResources().getDisplayMetrics().density;
        String monthTitle = new SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(dashboardDisplayCalendar.getTime());

        LinearLayout rootLayout = new LinearLayout(this);
        rootLayout.setOrientation(LinearLayout.VERTICAL);
        rootLayout.setPadding((int)(20 * density), (int)(20 * density), (int)(20 * density), (int)(8 * density));

        // 1. HEADER ROW (Title + Select All / Clear Pill)
        LinearLayout topHeaderRow = new LinearLayout(this);
        topHeaderRow.setOrientation(LinearLayout.HORIZONTAL);
        topHeaderRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams topHeaderLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        topHeaderLp.setMargins(0, 0, 0, (int)(12 * density));
        topHeaderRow.setLayoutParams(topHeaderLp);

        LinearLayout titleCol = new LinearLayout(this);
        titleCol.setOrientation(LinearLayout.VERTICAL);
        titleCol.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView tvDialogTitle = new TextView(this);
        tvDialogTitle.setText("Quick Total Calculator");
        tvDialogTitle.setTextSize(18f);
        tvDialogTitle.setTypeface(null, Typeface.BOLD);
        tvDialogTitle.setTextColor(Color.parseColor("#0F172A"));
        titleCol.addView(tvDialogTitle);

        TextView tvDialogSub = new TextView(this);
        tvDialogSub.setText(monthTitle + "  •  Includes Active Advances");
        tvDialogSub.setTextSize(12f);
        tvDialogSub.setTextColor(Color.parseColor("#64748B"));
        titleCol.addView(tvDialogSub);

        TextView btnToggleAll = new TextView(this);
        btnToggleAll.setText("Select All");
        btnToggleAll.setTextSize(12f);
        btnToggleAll.setTypeface(null, Typeface.BOLD);
        btnToggleAll.setTextColor(Color.parseColor("#0F172A"));
        btnToggleAll.setPadding((int)(12 * density), (int)(6 * density), (int)(12 * density), (int)(6 * density));
        android.graphics.drawable.GradientDrawable toggleBg = new android.graphics.drawable.GradientDrawable();
        toggleBg.setColor(Color.parseColor("#E2E8F0"));
        toggleBg.setCornerRadius(16 * density);
        btnToggleAll.setBackground(toggleBg);

        topHeaderRow.addView(titleCol);
        topHeaderRow.addView(btnToggleAll);
        rootLayout.addView(topHeaderRow);

        // 2. PINNED LIVE TOTAL SUMMARY CARD
        LinearLayout totalBanner = new LinearLayout(this);
        totalBanner.setOrientation(LinearLayout.VERTICAL);
        totalBanner.setPadding((int)(16 * density), (int)(14 * density), (int)(16 * density), (int)(14 * density));
        android.graphics.drawable.GradientDrawable bannerBg = new android.graphics.drawable.GradientDrawable();
        bannerBg.setColor(Color.parseColor("#0F172A"));
        bannerBg.setCornerRadius(18 * density);
        totalBanner.setBackground(bannerBg);
        LinearLayout.LayoutParams bannerLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bannerLp.setMargins(0, 0, 0, (int)(14 * density));
        totalBanner.setLayoutParams(bannerLp);

        TextView tvSelectedCount = new TextView(this);
        tvSelectedCount.setTextSize(12f);
        tvSelectedCount.setTextColor(Color.parseColor("#94A3B8"));
        tvSelectedCount.setTypeface(null, Typeface.BOLD);
        totalBanner.addView(tvSelectedCount);

        TextView tvGrandTotal = new TextView(this);
        tvGrandTotal.setTextSize(26f);
        tvGrandTotal.setTextColor(Color.WHITE);
        tvGrandTotal.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        tvGrandTotal.setPadding(0, (int)(4 * density), 0, (int)(6 * density));
        totalBanner.addView(tvGrandTotal);

        TextView tvBreakdown = new TextView(this);
        tvBreakdown.setTextSize(11.5f);
        tvBreakdown.setTextColor(Color.parseColor("#CBD5E1"));
        tvBreakdown.setTypeface(Typeface.MONOSPACE);
        totalBanner.addView(tvBreakdown);

        rootLayout.addView(totalBanner);

        // 3. SCROLLABLE MULTI-SELECT CHIT CARDS LIST
        ScrollView scrollView = new ScrollView(this);
        scrollView.setOverScrollMode(View.OVER_SCROLL_NEVER);
        int scrollHeight = dashboardChitSummaries.size() > 5
                ? (int)(360 * density)
                : ViewGroup.LayoutParams.WRAP_CONTENT;
        scrollView.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, scrollHeight));

        LinearLayout listContainer = new LinearLayout(this);
        listContainer.setOrientation(LinearLayout.VERTICAL);
        scrollView.addView(listContainer);
        rootLayout.addView(scrollView);

        final int count = dashboardChitSummaries.size();
        final boolean[] checkedStates = new boolean[count];
        final android.widget.CheckBox[] checkBoxes = new android.widget.CheckBox[count];
        final LinearLayout[] cardViews = new LinearLayout[count];

        // Pre-select the chit fund that the user long-pressed
        for (int i = 0; i < count; i++) {
            if (dashboardChitSummaries.get(i).id.equals(initialSelectedChitId)) {
                checkedStates[i] = true;
            }
        }

        final Runnable updateLiveTotals = () -> {
            int selectedCount = 0;
            double sumCur = 0.0;
            double sumPrev = 0.0;
            double sumAdv = 0.0;

            for (int i = 0; i < count; i++) {
                DashboardChitSummary item = dashboardChitSummaries.get(i);
                if (checkedStates[i]) {
                    selectedCount++;
                    sumCur += item.currentPending;
                    sumPrev += item.previousPending;
                    sumAdv += item.advancePending;
                }

                if (checkBoxes[i] != null) {
                    checkBoxes[i].setChecked(checkedStates[i]);
                }

                if (cardViews[i] != null) {
                    android.graphics.drawable.GradientDrawable cardBg = new android.graphics.drawable.GradientDrawable();
                    cardBg.setCornerRadius(16 * density);
                    if (checkedStates[i]) {
                        cardBg.setColor(Color.parseColor("#EEF2FF"));
                        cardBg.setStroke((int)(2 * density), Color.parseColor("#4338CA"));
                    } else {
                        cardBg.setColor(Color.parseColor("#F8FAFC"));
                        cardBg.setStroke((int)(1 * density), Color.parseColor("#CBD5E1"));
                    }
                    cardViews[i].setBackground(cardBg);
                }
            }

            double grandTotal = sumCur + sumPrev + sumAdv;
            tvSelectedCount.setText(selectedCount + " of " + count + " Chit Fund(s) Selected");
            tvGrandTotal.setText("₹" + String.format(Locale.getDefault(), "%,.1f", grandTotal));

            StringBuilder br = new StringBuilder();
            br.append("Cur: ₹").append(String.format(Locale.getDefault(), "%,.1f", sumCur));
            if (sumPrev > 0) {
                br.append("  |  Prev: ₹").append(String.format(Locale.getDefault(), "%,.1f", sumPrev));
            }
            if (sumAdv > 0) {
                br.append("  |  Adv: ₹").append(String.format(Locale.getDefault(), "%,.1f", sumAdv));
            }
            tvBreakdown.setText(br.toString());

            btnToggleAll.setText(selectedCount == count ? "Clear All" : "Select All");
        };

        // Build each selectable chit card
        for (int i = 0; i < count; i++) {
            final int idx = i;
            DashboardChitSummary item = dashboardChitSummaries.get(i);

            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.HORIZONTAL);
            card.setGravity(Gravity.CENTER_VERTICAL);
            card.setPadding((int)(12 * density), (int)(12 * density), (int)(14 * density), (int)(12 * density));
            LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            cardLp.setMargins(0, 0, 0, (int)(10 * density));
            card.setLayoutParams(cardLp);

            android.widget.CheckBox cb = new android.widget.CheckBox(this);
            cb.setChecked(checkedStates[i]);
            cb.setClickable(false);
            cb.setFocusable(false);
            cb.setButtonTintList(android.content.res.ColorStateList.valueOf(Color.parseColor("#4338CA")));
            card.addView(cb);

            LinearLayout infoCol = new LinearLayout(this);
            infoCol.setOrientation(LinearLayout.VERTICAL);
            LinearLayout.LayoutParams infoLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            infoLp.setMargins((int)(6 * density), 0, (int)(8 * density), 0);
            infoCol.setLayoutParams(infoLp);

            TextView tvChitName = new TextView(this);
            tvChitName.setText(item.name);
            tvChitName.setTextSize(14f);
            tvChitName.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
            tvChitName.setTextColor(Color.parseColor("#0F172A"));
            infoCol.addView(tvChitName);

            // Sub-label showing breakdown + active advance tag
            StringBuilder subText = new StringBuilder();
            if (item.totalPayable <= 0) {
                subText.append("Paid ✅");
            } else {
                subText.append("Cur: ₹").append(String.format(Locale.getDefault(), "%,.0f", item.currentPending));
                if (item.previousPending > 0) {
                    subText.append(" • Prev: ₹").append(String.format(Locale.getDefault(), "%,.0f", item.previousPending));
                }
                if (item.advanceCount > 0) {
                    subText.append(" • +").append(item.advanceCount).append(" Adv: ₹")
                           .append(String.format(Locale.getDefault(), "%,.0f", item.advancePending));
                }
            }

            TextView tvSub = new TextView(this);
            tvSub.setText(subText.toString());
            tvSub.setTextSize(11f);
            if (item.totalPayable <= 0) {
                tvSub.setTextColor(Color.parseColor("#15803D"));
                tvSub.setTypeface(null, Typeface.BOLD);
            } else if (item.advanceCount > 0) {
                tvSub.setTextColor(Color.parseColor("#4338CA"));
                tvSub.setTypeface(null, Typeface.BOLD);
            } else if (item.previousPending > 0) {
                tvSub.setTextColor(Color.parseColor("#DC2626"));
            } else {
                tvSub.setTextColor(Color.parseColor("#64748B"));
            }
            infoCol.addView(tvSub);
            card.addView(infoCol);

            TextView tvAmt = new TextView(this);
            tvAmt.setText("₹" + String.format(Locale.getDefault(), "%,.1f", item.totalPayable));
            tvAmt.setTextSize(14f);
            tvAmt.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
            tvAmt.setTextColor(item.totalPayable > 0 ? Color.parseColor("#0F172A") : Color.parseColor("#15803D"));
            card.addView(tvAmt);

            card.setOnClickListener(v -> {
                checkedStates[idx] = !checkedStates[idx];
                updateLiveTotals.run();
            });

            checkBoxes[i] = cb;
            cardViews[i] = card;
            listContainer.addView(card);
        }

        btnToggleAll.setOnClickListener(v -> {
            boolean allSelected = true;
            for (boolean b : checkedStates) {
                if (!b) { allSelected = false; break; }
            }
            for (int i = 0; i < count; i++) {
                checkedStates[i] = !allSelected;
            }
            updateLiveTotals.run();
        });

        // Paint initial totals & highlight styles
        updateLiveTotals.run();

        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(this);
        builder.setView(rootLayout);
        builder.setPositiveButton("Close", null);

        AlertDialog dialog = builder.create();
        dialog.show();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawableResource(R.drawable.dialog_rounded_window_bg);
        }
    }



    public double getSpecificCachedMemberInstallmentAmount(String targetChitId, String memberName, int installmentNum) {
        String compositeKey = targetChitId.trim() + "_" + memberName.trim();
        if (globalAdvanceStartCache.containsKey(compositeKey)) {
            int startInst = globalAdvanceStartCache.get(compositeKey);
            if (installmentNum > startInst && globalAdvanceRateCache.containsKey(compositeKey)) {
                return globalAdvanceRateCache.get(compositeKey);
            }
        }
        
        @SuppressWarnings("rawtypes")
        ArrayList amounts = globalChitAmountsCache.get(targetChitId);
        if (amounts != null && (installmentNum - 1) < amounts.size()) {
            Object amtObj = amounts.get(installmentNum - 1);
            if (amtObj != null) {
                try {
                    return Double.parseDouble(String.valueOf(amtObj));
                } catch (Exception e) {}
            }
        }
        return 0.0;
    }

    public void syncCurrentChitContextFromCloud() {
        if (chitId == null) return;

        // Fetching directly from cache. ZERO loading time!
        if (!globalChitStartDatesCache.containsKey(chitId)) return;

        frequencyType = globalChitFrequenciesCache.get(chitId);
        Integer instCount = globalChitInstallmentsCountCache.get(chitId);
        totalInstallmentsCount = (instCount != null) ? instCount : 0;
        firstInstallmentDateStr = globalChitStartDatesCache.get(chitId);
        baseChitInstallmentAmounts = globalChitAmountsCache.get(chitId);
        if (baseChitInstallmentAmounts == null) baseChitInstallmentAmounts = new ArrayList<>();

        String chitName = "";
        for (LedgerComponents.CloudChitItem item : globalChitsList) {
            if (item.id.equals(chitId)) {
                chitName = item.name;
                break;
            }
        }

        ViewGroup parent = (ViewGroup) tvFundTitle.getParent();
        if (parent != null && "headerWrapper".equals(parent.getTag())) {
            ViewGroup grandParent = (ViewGroup) parent.getParent();
            int index = grandParent.indexOfChild(parent);
            parent.removeView(tvFundTitle);
            grandParent.removeView(parent);
            
            LinearLayout.LayoutParams origLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            origLp.setMargins(0, 0, 0, (int)(12 * getResources().getDisplayMetrics().density));
            tvFundTitle.setLayoutParams(origLp);
            grandParent.addView(tvFundTitle, index);
        }
        
        tvFundTitle.setText("Chit Fund Matrix: " + chitName + "\n(Tap here for Full Summary)");
        tvFundTitle.setOnClickListener(v -> generateAndShowSummary(chitId));
        
        globalMembersList = globalChitMembersCache.get(chitId);
        if (globalMembersList == null) globalMembersList = new ArrayList<>();

        ArrayAdapter<String> membersAdapter = new ArrayAdapter<>(this, R.layout.list_item_member, globalMembersList);
        spMembers.setAdapter(membersAdapter);
        
        String currentMem = spMembers.getText().toString().trim();
        if (!globalMembersList.isEmpty()) {
            if (!globalMembersList.contains(currentMem)) {
                spMembers.setText(globalMembersList.get(0), false);
            }
        } else {
            spMembers.setText("", false);
        }

        resetInstallmentSelection();
        refreshFundMatrixTable();
    }

    public void resetInstallmentSelection() {
        selectedInstallmentsList.clear();
        btnSelectInstallments.setText("Tap to Select Installments");
    }

    public void refreshTransactionHistory() {
        tlHistoryTable.removeAllViews();
        TableRow headRow = new TableRow(this);
        headRow.setBackgroundResource(R.drawable.table_header_bg);
        headRow.setPadding(6, 12, 6, 12);

        android.graphics.drawable.GradientDrawable ledgerDivider = new android.graphics.drawable.GradientDrawable();
        ledgerDivider.setColor(Color.parseColor("#CBD5E1")); ledgerDivider.setSize(2, 2);
        tlHistoryTable.setShowDividers(TableLayout.SHOW_DIVIDER_MIDDLE);
        tlHistoryTable.setDividerDrawable(ledgerDivider);

        String[] headers = {"Date", "Chit Group", "Member Name", "Inst.", "Amount Paid"};
        for (String h : headers) {
            TextView tv = new TextView(this); tv.setText(h); tv.setPadding(20, 16, 20, 16); tv.setTextColor(Color.WHITE); tv.setTypeface(null, Typeface.BOLD); 
            if (h.equals("Member Name") || h.equals("Amount Paid")) tv.setGravity(Gravity.CENTER);
            headRow.addView(tv);
        }
        tlHistoryTable.addView(headRow);

        double runningCashTotal = 0;
        int transactionEntriesCount = 0;

        Cursor c = dbHelper.getReadableDatabase().rawQuery("SELECT * FROM payments ORDER BY timestamp DESC", null);
        while (c.moveToNext()) {
            String cId = c.getString(c.getColumnIndexOrThrow("chit_id"));
            if (!"ALL".equals(historyFilterChitId) && !historyFilterChitId.equals(cId)) continue;
            
            String rawMemName = c.getString(c.getColumnIndexOrThrow("member_name"));
            double amountPaid = c.getDouble(c.getColumnIndexOrThrow("amount"));
            runningCashTotal += amountPaid;
            transactionEntriesCount++;

            TableRow tr = new TableRow(this);
            tr.setPadding(6, 8, 6, 8);

            TextView tvDate = new TextView(this); tvDate.setText(c.getString(c.getColumnIndexOrThrow("date"))); tvDate.setPadding(20, 16, 20, 16); tvDate.setTextColor(Color.parseColor("#475569")); tr.addView(tvDate);
            
            String cName = "Unknown Group";
            for (LedgerComponents.CloudChitItem item : globalChitsList) { if (item.id.equals(cId)) cName = item.name; }

            TextView tvChit = new TextView(this); tvChit.setText(cName); tvChit.setPadding(20, 16, 20, 16); tvChit.setTypeface(Typeface.MONOSPACE, Typeface.BOLD); tvChit.setTextColor(Color.parseColor("#1E293B")); tr.addView(tvChit);
            
            LinearLayout memLayout = new LinearLayout(this);
            memLayout.setOrientation(LinearLayout.VERTICAL);
            memLayout.setGravity(Gravity.CENTER);
            
            TextView tvMem = new TextView(this); 
            tvMem.setText(rawMemName); 
            tvMem.setPadding(20, 16, 20, 16); 
            tvMem.setTypeface(Typeface.MONOSPACE, Typeface.BOLD); 
            tvMem.setTextColor(Color.parseColor("#1E293B")); 
            tvMem.setGravity(Gravity.CENTER); 
            memLayout.addView(tvMem);
            
            String note = c.getString(c.getColumnIndexOrThrow("notes"));
            if (note != null && !note.trim().isEmpty()) {
                tvMem.setPadding(20, 16, 20, 0); 
                TextView tvNote = new TextView(this);
                tvNote.setText("📝 " + note);
                tvNote.setTextSize(11);
                tvNote.setTextColor(Color.parseColor("#64748B"));
                tvNote.setPadding(20, 0, 20, 16);
                tvNote.setGravity(Gravity.CENTER);
                memLayout.addView(tvNote);
            }
            tr.addView(memLayout);
            
            LinearLayout badgeWrapper = new LinearLayout(this); badgeWrapper.setPadding(10, 6, 10, 6); badgeWrapper.setGravity(Gravity.CENTER);
            
            int logInstNum = c.getInt(c.getColumnIndexOrThrow("installment_num"));
            
            TextView tvInst = new TextView(this); tvInst.setText("Inst. " + logInstNum); tvInst.setPadding(14, 4, 14, 4); tvInst.setTextColor(Color.parseColor("#475569")); tvInst.setBackgroundResource(R.drawable.badge_unpaid_bg);
            badgeWrapper.addView(tvInst); tr.addView(badgeWrapper);
            
            TextView tvAmt = new TextView(this); 
            tvAmt.setText("₹" + String.format(Locale.getDefault(), "%,.1f", amountPaid)); 
            tvAmt.setPadding(20, 16, 20, 16); 
            tvAmt.setTypeface(null, Typeface.BOLD); 
            tvAmt.setTextColor(Color.parseColor("#047857")); 
            tvAmt.setGravity(Gravity.CENTER); 
            tr.addView(tvAmt);

            tlHistoryTable.addView(tr);
        }
        c.close();
        tvHistorySummary.setText("Total Funds Collected: ₹" + String.format(Locale.getDefault(), "%,.1f", runningCashTotal) + "  |  Total Transactions: " + transactionEntriesCount);
    }

    public void refreshFundMatrixTable() {
        for (android.animation.ValueAnimator existingAnim : activeSnakeAnimators) existingAnim.cancel();
        activeSnakeAnimators.clear();
        tlFundTable.removeAllViews();
        if (chitId == null) return;

        android.graphics.drawable.GradientDrawable gridLine = new android.graphics.drawable.GradientDrawable();
        gridLine.setColor(Color.parseColor("#CBD5E1")); gridLine.setSize(2, 2); 
        tlFundTable.setShowDividers(TableLayout.SHOW_DIVIDER_MIDDLE);
        tlFundTable.setDividerDrawable(gridLine);

        ArrayList<String> calculatedDatesHeaders = new ArrayList<>();
        SimpleDateFormat sdfInput = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault());
        SimpleDateFormat sdfOutput = new SimpleDateFormat("d MMM yyyy", Locale.getDefault());
        
        ArrayList<Integer> currentActiveIndices = new ArrayList<>();
        int elapsedIndex = -1;
        Calendar todayCal = Calendar.getInstance();

        try {
            Date startDate = sdfInput.parse(firstInstallmentDateStr);
            Calendar cal = Calendar.getInstance();
            
            for (int i = 0; i < totalInstallmentsCount; i++) {
                cal.setTime(startDate);
                if ("Monthly".equals(frequencyType)) {
                    cal.add(Calendar.MONTH, i);
                } else if ("Half Yearly".equals(frequencyType)) {
                    cal.add(Calendar.MONTH, i * 6);
                } else {
                    cal.add(Calendar.DATE, i * 7);
                }
                calculatedDatesHeaders.add(sdfOutput.format(cal.getTime()));
                
                boolean isCurrent = false;
                int cY = cal.get(Calendar.YEAR);
                int tY = todayCal.get(Calendar.YEAR);
                int cM = cal.get(Calendar.MONTH);
                int tM = todayCal.get(Calendar.MONTH);

                if ("Weekly".equals(frequencyType)) {
                    int cW = cal.get(Calendar.WEEK_OF_YEAR);
                    int tW = todayCal.get(Calendar.WEEK_OF_YEAR);
                    if (cW == tW && cY == tY) { isCurrent = true; }
                    if (cal.getTimeInMillis() <= todayCal.getTimeInMillis() || isCurrent) { elapsedIndex = i; }
                } else {
                    if (cY == tY && cM == tM) { isCurrent = true; }
                    if (cY < tY || (cY == tY && cM <= tM)) { elapsedIndex = i; }
                }
                
                if (isCurrent) currentActiveIndices.add(i);
            }
        } catch (Exception ignored) {}

        ArrayList<Integer> snakeIndices = new ArrayList<>(currentActiveIndices);
        if (snakeIndices.isEmpty() && elapsedIndex != -1) {
            snakeIndices.add(elapsedIndex);
        } else if (snakeIndices.isEmpty()) {
            snakeIndices.add(0);
        }

        if (!isMatrixVertical) {
            TableRow headerRow = new TableRow(this);
            headerRow.setBackgroundResource(R.drawable.table_header_bg);
            headerRow.setPadding(6, 12, 6, 12);

            TextView hNo = new TextView(this); hNo.setText("No."); hNo.setPadding(20, 16, 20, 16); hNo.setTextColor(Color.WHITE); hNo.setTypeface(null, Typeface.BOLD); headerRow.addView(hNo);
            TextView hName = new TextView(this); hName.setText("Member Name"); hName.setPadding(20, 16, 20, 16); hName.setTextColor(Color.WHITE); hName.setTypeface(null, Typeface.BOLD); hName.setGravity(Gravity.CENTER); headerRow.addView(hName);

            int dateIdx = 0;
            for (String dateStr : calculatedDatesHeaders) {
                TextView hDate = new TextView(this); 
                hDate.setText(dateStr); 
                hDate.setPadding(24, 16, 24, 16); 
                
                if (currentActiveIndices.contains(dateIdx)) {
                    hDate.setTextColor(Color.parseColor("#34D399"));
                } else {
                    hDate.setTextColor(Color.WHITE);
                }
                hDate.setTypeface(null, Typeface.BOLD); 
                headerRow.addView(hDate);
                dateIdx++;
            }
            tlFundTable.addView(headerRow);

            int serialCounter = 1;
            for (String name : globalMembersList) {
                TableRow memberRow = new TableRow(this);
                memberRow.setPadding(6, 8, 6, 8);

                TextView tvSerial = new TextView(this); tvSerial.setText(String.valueOf(serialCounter++)); tvSerial.setPadding(20, 16, 20, 16); tvSerial.setTextColor(Color.parseColor("#64748B")); memberRow.addView(tvSerial);
                TextView tvName = new TextView(this); tvName.setText(name); tvName.setPadding(20, 16, 20, 16); tvName.setTypeface(Typeface.MONOSPACE, Typeface.BOLD); tvName.setTextColor(Color.parseColor("#1E293B")); tvName.setGravity(Gravity.CENTER); memberRow.addView(tvName);

                for (int i = 1; i <= totalInstallmentsCount; i++) {
                    LinearLayout cellContainer = new LinearLayout(this); cellContainer.setPadding(12, 8, 12, 8); cellContainer.setGravity(Gravity.CENTER);
                    TextView tvStatusCell = new TextView(this); tvStatusCell.setTextSize(13); tvStatusCell.setPadding(16, 6, 16, 6); tvStatusCell.setTypeface(null, Typeface.BOLD);
                    
                    double expectedAmt = getSpecificCachedMemberInstallmentAmount(chitId, name, i);
                    String compositeKey = chitId.trim() + "_" + name.trim() + "_" + i;

                    double paidAmt = globalPaymentsCache.containsKey(compositeKey) ? globalPaymentsCache.get(compositeKey) : 0.0;
                    
                    boolean isFullyPaid = (paidAmt >= expectedAmt && expectedAmt > 0);

                    if (isFullyPaid) {
                        tvStatusCell.setText(" Paid ✅ "); tvStatusCell.setTextColor(Color.parseColor("#047857")); tvStatusCell.setBackgroundResource(R.drawable.badge_paid_bg);
                    } else if (paidAmt > 0) {
                        tvStatusCell.setText(" Part ⏳ "); tvStatusCell.setTextColor(Color.parseColor("#B45309")); 
                        android.graphics.drawable.GradientDrawable partBg = new android.graphics.drawable.GradientDrawable();
                        partBg.setColor(Color.parseColor("#FEF3C7")); partBg.setCornerRadius(16f);
                        tvStatusCell.setBackground(partBg);
                    } else {
                        tvStatusCell.setText(" Pending "); tvStatusCell.setTextColor(Color.parseColor("#475569")); tvStatusCell.setBackgroundResource(R.drawable.badge_unpaid_bg);
                    }

                    if (snakeIndices.contains(i - 1)) {
                        final PremiumUI.SnakeBorderDrawable snakeDrawable = new PremiumUI.SnakeBorderDrawable(Color.parseColor("#10B981"), isFullyPaid ? Color.parseColor("#E6F4EA") : Color.parseColor("#F1F5F9"), 32f);
                        cellContainer.setBackground(snakeDrawable);
                        android.animation.ValueAnimator anim = android.animation.ValueAnimator.ofFloat(0f, 1f); anim.setDuration(1600); anim.setRepeatCount(android.animation.ValueAnimator.INFINITE); anim.setInterpolator(new android.view.animation.LinearInterpolator());
                        anim.addUpdateListener(animation -> snakeDrawable.setAnimationProgress(-(float) animation.getAnimatedValue()));
                        anim.start(); activeSnakeAnimators.add(anim);
                    }
                    cellContainer.addView(tvStatusCell); memberRow.addView(cellContainer);
                }
                tlFundTable.addView(memberRow);
            }
        } else {
            TableRow headerRow = new TableRow(this);
            headerRow.setBackgroundResource(R.drawable.table_header_bg);
            headerRow.setPadding(6, 12, 6, 12);

            TextView hInst = new TextView(this); hInst.setText("Inst."); hInst.setPadding(20, 16, 20, 16); hInst.setTextSize(14); hInst.setTypeface(null, Typeface.BOLD); hInst.setTextColor(Color.WHITE); hInst.setGravity(Gravity.CENTER); headerRow.addView(hInst);
            TextView hDate = new TextView(this); hDate.setText("Due Date"); hDate.setPadding(20, 16, 20, 16); hDate.setTextSize(14); hDate.setTypeface(null, Typeface.BOLD); hDate.setTextColor(Color.WHITE); hDate.setGravity(Gravity.CENTER); headerRow.addView(hDate);

            for (String name : globalMembersList) {
                TextView hMemCol = new TextView(this); hMemCol.setText(name); hMemCol.setPadding(20, 16, 20, 16); hMemCol.setTypeface(Typeface.MONOSPACE, Typeface.BOLD); hMemCol.setTextColor(Color.WHITE); hMemCol.setGravity(Gravity.CENTER); headerRow.addView(hMemCol);
            }
            tlFundTable.addView(headerRow);

            for (int i = 1; i <= totalInstallmentsCount; i++) {
                int colIdx = i - 1;
                TableRow instRow = new TableRow(this);
                instRow.setPadding(6, 8, 6, 8);

                TextView tvInstNum = new TextView(this); 
                tvInstNum.setText("#" + i); 
                tvInstNum.setPadding(20, 16, 20, 16); 
                tvInstNum.setGravity(Gravity.CENTER);
                
                TextView tvInstDate = new TextView(this); 
                tvInstDate.setText(calculatedDatesHeaders.get(colIdx)); 
                tvInstDate.setPadding(20, 16, 20, 16); 
                tvInstDate.setGravity(Gravity.CENTER); 
                
                if (currentActiveIndices.contains(colIdx)) {
                    tvInstNum.setTextColor(Color.parseColor("#15803D"));
                    tvInstNum.setTypeface(null, Typeface.BOLD);
                    
                    tvInstDate.setTextColor(Color.parseColor("#15803D"));
                    tvInstDate.setTypeface(null, Typeface.BOLD);
                } else {
                    tvInstNum.setTextColor(Color.parseColor("#0F172A"));
                    tvInstNum.setTypeface(null, Typeface.BOLD);
                    
                    tvInstDate.setTextColor(Color.parseColor("#475569"));
                    tvInstDate.setTypeface(null, Typeface.NORMAL);
                }
                
                instRow.addView(tvInstNum);
                instRow.addView(tvInstDate);

                for (String name : globalMembersList) {
                    LinearLayout cellContainer = new LinearLayout(this); cellContainer.setPadding(12, 8, 12, 8); cellContainer.setGravity(Gravity.CENTER);
                    TextView tvStatusCell = new TextView(this); tvStatusCell.setTextSize(13); tvStatusCell.setPadding(16, 6, 16, 6); tvStatusCell.setTypeface(null, Typeface.BOLD);
                    
                    double expectedAmt = getSpecificCachedMemberInstallmentAmount(chitId, name, i);
                    String compositeKey = chitId.trim() + "_" + name.trim() + "_" + i;
                    double paidAmt = globalPaymentsCache.containsKey(compositeKey) ? globalPaymentsCache.get(compositeKey) : 0.0;
                    
                    boolean isFullyPaid = (paidAmt >= expectedAmt && expectedAmt > 0);

                    if (isFullyPaid) {
                        tvStatusCell.setText(" Paid ✅ "); tvStatusCell.setTextColor(Color.parseColor("#047857")); tvStatusCell.setBackgroundResource(R.drawable.badge_paid_bg);
                    } else if (paidAmt > 0) {
                        tvStatusCell.setText(" Part ⏳ "); tvStatusCell.setTextColor(Color.parseColor("#B45309")); 
                        android.graphics.drawable.GradientDrawable partBg = new android.graphics.drawable.GradientDrawable();
                        partBg.setColor(Color.parseColor("#FEF3C7")); partBg.setCornerRadius(16f);
                        tvStatusCell.setBackground(partBg);
                    } else {
                        tvStatusCell.setText(" Pending "); tvStatusCell.setTextColor(Color.parseColor("#475569")); tvStatusCell.setBackgroundResource(R.drawable.badge_unpaid_bg);
                    }

                    if (snakeIndices.contains(colIdx)) {
                        final PremiumUI.SnakeBorderDrawable snakeDrawable = new PremiumUI.SnakeBorderDrawable(Color.parseColor("#10B981"), isFullyPaid ? Color.parseColor("#E6F4EA") : Color.parseColor("#F1F5F9"), 32f);
                        cellContainer.setBackground(snakeDrawable);
                        android.animation.ValueAnimator anim = android.animation.ValueAnimator.ofFloat(0f, 1f); anim.setDuration(1600); anim.setRepeatCount(android.animation.ValueAnimator.INFINITE); anim.setInterpolator(new android.view.animation.LinearInterpolator());
                        anim.addUpdateListener(animation -> snakeDrawable.setAnimationProgress(-(float) animation.getAnimatedValue()));
                        anim.start(); activeSnakeAnimators.add(anim);
                    }
                    cellContainer.addView(tvStatusCell); instRow.addView(cellContainer);
                }
                tlFundTable.addView(instRow);
            }
        }
    }

    public void refreshAdvancesTable() {
        tlAdvancesTable.removeAllViews();
        TableRow headRow = new TableRow(this);
        headRow.setBackgroundResource(R.drawable.table_header_bg);
        headRow.setPadding(6, 12, 6, 12);

        android.graphics.drawable.GradientDrawable advancesDivider = new android.graphics.drawable.GradientDrawable();
        advancesDivider.setColor(Color.parseColor("#CBD5E1")); advancesDivider.setSize(2, 2);
        tlAdvancesTable.setShowDividers(TableLayout.SHOW_DIVIDER_MIDDLE);
        tlAdvancesTable.setDividerDrawable(advancesDivider);

        String[] headers = {"Date Locked", "Chit Group", "Member Name", "Inst. #", "Advance Paid Out", "New Rate"};
        for (String h : headers) {
            TextView tv = new TextView(this); tv.setText(h); tv.setPadding(20, 16, 20, 16); tv.setTextColor(Color.WHITE); tv.setTypeface(null, Typeface.BOLD); 
            if (h.equals("Member Name") || h.equals("Advance Paid Out")) tv.setGravity(Gravity.CENTER);
            headRow.addView(tv);
        }
        tlAdvancesTable.addView(headRow);

        Cursor c = dbHelper.getReadableDatabase().rawQuery("SELECT * FROM advances ORDER BY date DESC", null);
        while (c.moveToNext()) {
            TableRow tr = new TableRow(this);
            tr.setPadding(6, 8, 6, 8);

            String advanceId = String.valueOf(c.getLong(c.getColumnIndexOrThrow("id")));
            String cId = c.getString(c.getColumnIndexOrThrow("chit_id"));
            String cName = "Unknown Group";
            for (LedgerComponents.CloudChitItem item : globalChitsList) { if (item.id.equals(cId)) cName = item.name; }

            TextView tvDate = new TextView(this); tvDate.setText(c.getString(c.getColumnIndexOrThrow("date"))); tvDate.setPadding(20, 16, 20, 16); tvDate.setTextColor(Color.parseColor("#475569")); tr.addView(tvDate);
            TextView tvChit = new TextView(this); tvChit.setText(cName); tvChit.setPadding(20, 16, 20, 16); tvChit.setTypeface(Typeface.MONOSPACE, Typeface.BOLD); tvChit.setTextColor(Color.parseColor("#1E293B")); tr.addView(tvChit);
            
            LinearLayout memLayout = new LinearLayout(this);
            memLayout.setOrientation(LinearLayout.VERTICAL);
            memLayout.setGravity(Gravity.CENTER);
            
            String rawMemName = c.getString(c.getColumnIndexOrThrow("member_name"));
            TextView tvMem = new TextView(this); 
            tvMem.setText(rawMemName); 
            tvMem.setPadding(20, 16, 20, 16); 
            tvMem.setTypeface(Typeface.MONOSPACE, Typeface.BOLD); 
            tvMem.setTextColor(Color.parseColor("#1E293B")); 
            tvMem.setGravity(Gravity.CENTER); 
            memLayout.addView(tvMem);
            
            String note = c.getString(c.getColumnIndexOrThrow("notes"));
            if (note != null && !note.trim().isEmpty()) {
                tvMem.setPadding(20, 16, 20, 0); 
                TextView tvNote = new TextView(this);
                tvNote.setText("📝 " + note);
                tvNote.setTextSize(11);
                tvNote.setTextColor(Color.parseColor("#64748B"));
                tvNote.setPadding(20, 0, 20, 16);
                tvNote.setGravity(Gravity.CENTER);
                memLayout.addView(tvNote);
            }
            tr.addView(memLayout);
            
            int instNum = c.getInt(c.getColumnIndexOrThrow("installment_num"));
            TextView tvInst = new TextView(this); tvInst.setText("Inst. " + instNum); tvInst.setPadding(20, 16, 20, 16); tvInst.setTextColor(Color.parseColor("#475569")); tr.addView(tvInst);
            
            double advAmount = c.getDouble(c.getColumnIndexOrThrow("advance_amount"));
            TextView tvAdv = new TextView(this); 
            tvAdv.setText("₹" + String.format(Locale.getDefault(), "%,.1f", advAmount)); 
            tvAdv.setPadding(20, 16, 20, 16); 
            tvAdv.setTypeface(null, Typeface.BOLD); 
            tvAdv.setTextColor(Color.parseColor("#E11D48")); 
            tvAdv.setGravity(Gravity.CENTER); 
            tr.addView(tvAdv);
            
            double newAmt = c.getDouble(c.getColumnIndexOrThrow("new_amount"));
            TextView tvRate = new TextView(this); tvRate.setText("₹" + String.format(Locale.getDefault(), "%,.1f", newAmt)); tvRate.setPadding(20, 16, 20, 16); tvRate.setTypeface(null, Typeface.BOLD); tvRate.setTextColor(Color.parseColor("#047857")); tvRate.setGravity(Gravity.CENTER); tr.addView(tvRate);

            tr.setOnLongClickListener(v -> {
                new MaterialAlertDialogBuilder(MainActivity.this)
                        .setTitle("Advance Options")
                        .setItems(new String[]{"Edit Advance Record"}, (dialogInterface, which) -> {
                            if (which == 0) {
                                dialogEngine.showEditAdvanceDialog(advanceId, cId, rawMemName, instNum, advAmount, newAmt, note);
                            }
                        })
                        .show();
                return true;
            });

            tlAdvancesTable.addView(tr);
        }
        c.close();
    }

    public void refreshGlobalNoteCard() {
        android.content.SharedPreferences prefs = getSharedPreferences("ChitPrefs", Context.MODE_PRIVATE);
        java.util.Set<String> notesSet = prefs.getStringSet("global_notes_set", new java.util.HashSet<>());
        
        currentGlobalNotesList.clear();
        currentGlobalNotesList.addAll(notesSet);

        if (notesAnimationRunnable != null) {
            notesAnimationHandler.removeCallbacks(notesAnimationRunnable);
        }

        if (globalNoteContainer == null) {
            globalNoteContainer = new LinearLayout(this);
            globalNoteContainer.setOrientation(LinearLayout.VERTICAL);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMargins(50, 40, 50, 30); 
            globalNoteContainer.setLayoutParams(lp);

            ViewGroup targetGroup = (ViewGroup) tabContainerCollect;
            if (targetGroup instanceof ScrollView) {
                targetGroup = (ViewGroup) ((ScrollView) targetGroup).getChildAt(0);
            }
            targetGroup.addView(globalNoteContainer, 0);
        }

        globalNoteContainer.removeAllViews();

        if (currentGlobalNotesList.isEmpty()) {
            globalNoteContainer.setVisibility(View.GONE);
            return;
        }

        globalNoteContainer.setVisibility(View.VISIBLE);
        
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setPadding(50, 40, 50, 40);
        card.setGravity(Gravity.CENTER_VERTICAL);

        if (noteCardAnimator != null) {
            noteCardAnimator.cancel();
        }

        float noteRadius = 16 * getResources().getDisplayMetrics().density; 
        final PremiumUI.SnakeBorderDrawable snakeBg = new PremiumUI.SnakeBorderDrawable(Color.parseColor("#0F172A"), Color.WHITE, noteRadius);
        card.setBackground(snakeBg);

        card.setElevation(12f); 
        card.setOutlineProvider(new android.view.ViewOutlineProvider() {
            @Override
            public void getOutline(View view, android.graphics.Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), noteRadius);
            }
        });
        card.setClipToOutline(true);

        noteCardAnimator = android.animation.ValueAnimator.ofFloat(0f, 1f);
        noteCardAnimator.setDuration(1600); 
        noteCardAnimator.setRepeatCount(android.animation.ValueAnimator.INFINITE);
        noteCardAnimator.setInterpolator(new android.view.animation.LinearInterpolator());
        noteCardAnimator.addUpdateListener(animation -> {
            snakeBg.setAnimationProgress(-(float) animation.getAnimatedValue());
            card.postInvalidateOnAnimation();
        });
        noteCardAnimator.start();

        TextView icon = new TextView(this);
        icon.setText("📌");
        icon.setTextSize(20);
        icon.setPadding(0, 0, 30, 0);
        card.addView(icon);

        TextView tvNote = new TextView(this);
        tvNote.setTextColor(Color.parseColor("#1E293B"));
        tvNote.setTextSize(14f);
        tvNote.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        tvNote.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        card.addView(tvNote);

        globalNoteContainer.addView(card);

        card.setOnTouchListener(new View.OnTouchListener() {
            private float startX;
            private float startTouchX;

            @Override
            public boolean onTouch(View view, android.view.MotionEvent event) {
                switch (event.getAction()) {
                    case android.view.MotionEvent.ACTION_DOWN:
                        startX = view.getTranslationX();
                        startTouchX = event.getRawX();
                        view.getParent().requestDisallowInterceptTouchEvent(true);
                        return true;
                    case android.view.MotionEvent.ACTION_MOVE:
                        float dX = event.getRawX() - startTouchX;
                        if (dX > 0) { 
                            view.setTranslationX(startX + dX);
                            view.setAlpha(1f - (dX / view.getWidth()));
                        }
                        return true;
                    case android.view.MotionEvent.ACTION_UP:
                    case android.view.MotionEvent.ACTION_CANCEL:
                        view.getParent().requestDisallowInterceptTouchEvent(false);
                        if (view.getTranslationX() > view.getWidth() / 3) {
                            view.animate().translationX(view.getWidth()).alpha(0).setDuration(250)
                                    .withEndAction(() -> {
                                        globalNoteContainer.setVisibility(View.GONE);
                                        view.setTranslationX(0);
                                        view.setAlpha(1);
                                    }).start();
                        } else { 
                            view.animate().translationX(0).alpha(1).setDuration(250).start();
                        }
                        return true;
                }
                return false;
            }
        });

        currentGlobalNoteIndex = 0;
        tvNote.setText(currentGlobalNotesList.get(currentGlobalNoteIndex));
        
        if (currentGlobalNotesList.size() > 1) {
            notesAnimationRunnable = new Runnable() {
                @Override
                public void run() {
                    tvNote.animate().alpha(0f).setDuration(600).withEndAction(() -> {
                        currentGlobalNoteIndex = (currentGlobalNoteIndex + 1) % currentGlobalNotesList.size();
                        tvNote.setText(currentGlobalNotesList.get(currentGlobalNoteIndex));
                        tvNote.animate().alpha(1f).setDuration(600).start();
                    }).start();
                    notesAnimationHandler.postDelayed(this, 4500);
                }
            };
            notesAnimationHandler.postDelayed(notesAnimationRunnable, 4500);
        }
    }

    public void showDeleteChitSelectionDialog() {
        if (globalChitsList == null || globalChitsList.isEmpty()) {
            Toast.makeText(this, "No Chit Fund groups available to delete.", Toast.LENGTH_SHORT).show();
            return;
        }

        String[] chitNames = new String[globalChitsList.size()];
        for (int i = 0; i < globalChitsList.size(); i++) {
            chitNames[i] = globalChitsList.get(i).name;
        }

        new MaterialAlertDialogBuilder(this)
                .setTitle("Select Chit Group to Delete")
                .setItems(chitNames, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        LedgerComponents.CloudChitItem chosenChit = globalChitsList.get(which);
                        showFinalDeleteConfirmationDialog(chosenChit.id, chosenChit.name);
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showFinalDeleteConfirmationDialog(final String targetedDeleteId, String chitName) {
        new MaterialAlertDialogBuilder(this)
                .setTitle("Delete \"" + chitName + "\"?")
                .setMessage("Are you sure you want to permanently delete this group? All ledger logs, member lists, payments, and advances will be completely wiped from the database.")
                .setPositiveButton("Delete Permanently", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        executeCloudChitDeletion(targetedDeleteId);
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void executeCloudChitDeletion(final String targetedDeleteId) {
        dbHelper.deleteChitFull(targetedDeleteId);
        Toast.makeText(MainActivity.this, "Chit Group deleted successfully!", Toast.LENGTH_SHORT).show();
        
        if (targetedDeleteId.equals(chitId)) {
            chitId = null;
            globalMembersList.clear();
            tlFundTable.removeAllViews();
            tvFundTitle.setText("No active Chit Fund found. Create one using the menu!");
            llFormContainer.setVisibility(View.GONE);
        }
        
        loadAllDataFromDatabase();
    }
}
