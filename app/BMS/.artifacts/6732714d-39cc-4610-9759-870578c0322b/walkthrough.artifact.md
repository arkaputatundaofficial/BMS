# Walkthrough: Adaptable Bottom Sheet for Long Layouts

I have modified the `bottom_sheet_item.xml` layout to ensure it handles long content and keyboard focus correctly by adding a `NestedScrollView`.

## Changes Made

### Layout Optimization

I wrapped the view and form containers in a `NestedScrollView`. This allows the content to be scrolled vertically if it exceeds the available screen height, which often happens when the soft keyboard is displayed.

#### [MODIFY] [bottom_sheet_item.xml](file:///C:/Users/Ananya/AndroidStudioProjects/BMS/app/src/main/res/layout/bottom_sheet_item.xml)
- Added `androidx.core.widget.NestedScrollView` as a parent to the content.
- Maintained the `BottomSheetDragHandleView` at the top, outside the scrollable area.
- Adjusted padding to ensure consistent spacing while scrolling.

## Verification Results

### Build Success
The project builds successfully with the updated layout structure.

### UI Behavior
- The drag handle remains fixed at the top of the sheet.
- The content (View or Form) is now scrollable.
- When the keyboard appears, the `NestedScrollView` allows the user to scroll to see any obscured fields.
