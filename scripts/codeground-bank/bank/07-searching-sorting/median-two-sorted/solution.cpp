// k-th smallest (1-based) of a[i..] and b[j..], dropping about k/2 values per step
static int kth(const vector<int>& a, int i, const vector<int>& b, int j, int k) {
    while (true) {
        if (i == (int)a.size()) return b[j + k - 1];
        if (j == (int)b.size()) return a[i + k - 1];
        if (k == 1) return min(a[i], b[j]);
        int step = k / 2;
        int ia = min((int)a.size(), i + step) - 1, jb = min((int)b.size(), j + step) - 1;
        if (a[ia] <= b[jb]) { k -= ia - i + 1; i = ia + 1; }
        else { k -= jb - j + 1; j = jb + 1; }
    }
}

double solve(vector<int>& a, vector<int>& b) {
    int t = a.size() + b.size();
    if (t % 2) return kth(a, 0, b, 0, t / 2 + 1);
    return ((double)kth(a, 0, b, 0, t / 2) + kth(a, 0, b, 0, t / 2 + 1)) / 2.0;
}
