vector<int> solve(vector<int>& a, vector<int>& b) {
    vector<int> x(a), y(b), out;
    sort(x.begin(), x.end());
    sort(y.begin(), y.end());
    size_t i = 0, j = 0;
    while (i < x.size() && j < y.size()) {
        if (x[i] < y[j]) i++;
        else if (x[i] > y[j]) j++;
        else {
            if (out.empty() || out.back() != x[i]) out.push_back(x[i]);
            i++; j++;
        }
    }
    return out;
}
