// suffix automaton: every state adds len(state) - len(link(state)) new substrings
int solve(string s) {
    int n = s.size();
    vector<int> len(2 * n + 1, 0), link(2 * n + 1, -1);
    vector<array<int, 26>> nx(2 * n + 1);
    for (auto& a : nx) a.fill(-1);
    int sz = 1, last = 0;
    for (char ch : s) {
        int c = ch - 'a', cur = sz++;
        len[cur] = len[last] + 1;
        int p = last;
        while (p != -1 && nx[p][c] == -1) { nx[p][c] = cur; p = link[p]; }
        if (p == -1) link[cur] = 0;
        else {
            int q = nx[p][c];
            if (len[p] + 1 == len[q]) link[cur] = q;
            else {
                int cl = sz++;
                len[cl] = len[p] + 1; nx[cl] = nx[q]; link[cl] = link[q];
                while (p != -1 && nx[p][c] == q) { nx[p][c] = cl; p = link[p]; }
                link[q] = link[cur] = cl;
            }
        }
        last = cur;
    }
    long long total = 0;
    for (int v = 1; v < sz; v++) total += len[v] - len[link[v]];
    return (int)total;
}
