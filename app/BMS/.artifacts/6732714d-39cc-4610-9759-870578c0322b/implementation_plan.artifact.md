# Make Bottom Sheet Item Adaptable to Long Layouts and Keyboard Focus

This plan addresses the requirement to make the `ItemBottomSheet` scrollable when the layout is long or when the soft keyboard is focused, ensuring all form fields remain accessible.

## Proposed Changes

### [Component Name] UI Layout

We will wrap the main content of the bottom sheet in a `NestedScrollView` to allow vertical scrolling.

#### [MODIFY] [bottom_sheet_item.xml](file:///C:/Users/Ananya/AndroidStudioProjects/BMS/app/src/main/res/layout/bottom_sheet_item.xml)
- Wrap the view and form containers in an `androidx.core.widget.NestedScrollView`.
- Move the padding from the root `LinearLayout` to the content container inside the `NestedScrollView` for better scrolling behavior.
- Ensure the `BottomSheetDragHandleView` remains outside the scroll view so it stays at the top.

## Verification Plan

### Automated Tests
- I will run a build to ensure no layout errors are introduced.

### Manual Verification
- Deploy the app and open the "Add Item" or "Edit Item" bottom sheet.
- Verify that the bottom sheet is scrollable if the content exceeds the screen height.
- Focus on a text field at the bottom (like "Category" or "Is Active") and verify that the keyboard doesn't obscure the field and that the view can be scrolled to reach it.
