int solve(vector<int>& citations) {
    vector<int> c = citations;
    sort(c.rbegin(), c.rend());
    int h = 0;
    while (h < (int)c.size() && c[h] >= h + 1) h++;
    return h;
}
