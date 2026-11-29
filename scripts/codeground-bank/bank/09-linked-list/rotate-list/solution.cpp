ListNode* solve(ListNode* head, int k) {
    vector<ListNode*> v;
    for (ListNode* p = head; p; p = p->next) v.push_back(p);
    int n = v.size();
    if (n == 0) return nullptr;
    int s = k % n;
    if (s == 0) return head;
    v[n - 1]->next = v[0];
    v[n - s - 1]->next = nullptr;
    return v[n - s];
}
