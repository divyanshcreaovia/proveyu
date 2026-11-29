ListNode* solve(ListNode* head) {
    if (!head || !head->next) return head;
    ListNode* second = head->next;
    head->next = solve(second->next);
    second->next = head;
    return second;
}
