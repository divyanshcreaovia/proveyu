vector<int> solve(vector<vector<int>>& ops) {
    vector<int> a, out;
    for (auto& op : ops) {
        if (op[0] == 1) {
            a.push_back(op[1]);
            int i = a.size() - 1;
            while (i > 0 && a[(i - 1) / 2] > a[i]) { swap(a[(i - 1) / 2], a[i]); i = (i - 1) / 2; }
        } else if (op[0] == 2) {
            out.push_back(a[0]);
            a[0] = a.back(); a.pop_back();
            int n = a.size(), i = 0;
            while (true) {
                int l = 2 * i + 1, r = l + 1, m = i;
                if (l < n && a[l] < a[m]) m = l;
                if (r < n && a[r] < a[m]) m = r;
                if (m == i) break;
                swap(a[i], a[m]); i = m;
            }
        } else {
            out.push_back(a[0]);
        }
    }
    return out;
}
