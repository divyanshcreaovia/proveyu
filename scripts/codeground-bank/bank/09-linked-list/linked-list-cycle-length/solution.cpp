int solve(ListNode* head) {
    unordered_map<ListNode*, int> idx;
    int i = 0;
    for (ListNode* p = head; p; p = p->next, i++) {
        auto it = idx.find(p);
        if (it != idx.end()) return i - it->second;
        idx[p] = i;
    }
    return 0;
}
