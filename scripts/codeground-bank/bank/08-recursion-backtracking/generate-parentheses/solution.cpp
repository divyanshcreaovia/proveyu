vector<string> solve(int n) {
    // every string of 2n brackets (bit set = ")"), keep the balanced ones
    vector<string> out;
    for (int mask = 0; mask < (1 << (2 * n)); mask++) {
        string s;
        int bal = 0;
        bool ok = true;
        for (int i = 2 * n - 1; i >= 0 && ok; i--) {
            if (mask >> i & 1) { s += ')'; bal--; } else { s += '('; bal++; }
            if (bal < 0) ok = false;
        }
        if (ok && bal == 0) out.push_back(s);
    }
    sort(out.begin(), out.end());
    return out;
}
