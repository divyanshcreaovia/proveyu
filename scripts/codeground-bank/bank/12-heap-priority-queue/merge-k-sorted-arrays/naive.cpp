vector<int> solve(vector<vector<int>>& lists) {
    int k = lists.size();
    vector<int> at(k, 0), out;
    while (true) {
        int best = -1;
        for (int r = 0; r < k; r++)
            if (at[r] < (int)lists[r].size() && (best < 0 || lists[r][at[r]] < lists[best][at[best]])) best = r;
        if (best < 0) break;
        out.push_back(lists[best][at[best]++]);
    }
    return out;
}
