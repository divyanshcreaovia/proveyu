static int N, cnt;
static bool col[16], diagA[32], diagB[32];

static void row(int r) {
    if (r == N) { cnt++; return; }
    for (int c = 0; c < N; c++) {
        if (col[c] || diagA[r + c] || diagB[r - c + N]) continue;
        col[c] = diagA[r + c] = diagB[r - c + N] = true;
        row(r + 1);
        col[c] = diagA[r + c] = diagB[r - c + N] = false;
    }
}

int solve(int n) {
    N = n; cnt = 0;
    row(0);
    return cnt;
}
